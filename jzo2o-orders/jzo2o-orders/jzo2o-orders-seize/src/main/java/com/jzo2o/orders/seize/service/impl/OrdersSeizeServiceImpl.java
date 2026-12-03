package com.jzo2o.orders.seize.service.impl;

import cn.hutool.core.util.ObjectUtil;
import co.elastic.clients.elasticsearch._types.GeoDistanceType;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.json.JsonData;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.jzo2o.api.customer.ServeProviderApi;
import com.jzo2o.api.customer.ServeSkillApi;
import com.jzo2o.api.customer.dto.response.ServeProviderResDTO;
import com.jzo2o.common.expcetions.ForbiddenOperationException;
import com.jzo2o.common.utils.CollUtils;
import com.jzo2o.common.utils.DateUtils;
import com.jzo2o.es.core.ElasticSearchTemplate;
import com.jzo2o.es.utils.SearchResponseUtils;
import com.jzo2o.es.utils.TermUtils;
import com.jzo2o.mvc.utils.UserContext;
import com.jzo2o.orders.base.config.OrderStateMachine;
import com.jzo2o.orders.base.constants.EsIndexConstants;
import com.jzo2o.orders.base.constants.FieldConstants;
import com.jzo2o.orders.base.constants.RedisConstants;
import com.jzo2o.orders.base.enums.OrderStatusChangeEventEnum;
import com.jzo2o.orders.base.enums.OrderStatusEnum;
import com.jzo2o.orders.base.enums.ServeStatusEnum;
import com.jzo2o.orders.base.mapper.OrdersMapper;
import com.jzo2o.orders.base.mapper.OrdersSeizeMapper;
import com.jzo2o.orders.base.mapper.OrdersServeMapper;
import com.jzo2o.orders.base.mapper.ServeProviderSyncMapper;
import com.jzo2o.orders.base.model.domain.Orders;
import com.jzo2o.orders.base.model.domain.OrdersSeize;
import com.jzo2o.orders.base.model.domain.OrdersServe;
import com.jzo2o.orders.base.model.domain.ServeProviderSync;
import com.jzo2o.orders.base.properties.DispatchProperties;
import com.jzo2o.orders.base.utils.RedisUtils;
import com.jzo2o.orders.base.utils.ServeTimeUtils;
import com.jzo2o.orders.seize.model.dto.response.OrdersSeizeListResDTO;
import com.jzo2o.orders.seize.model.es.OrdersSeizeESDoc;
import com.jzo2o.orders.seize.service.IOrdersSeizeService;
import com.jzo2o.redis.annotations.Lock;
import com.jzo2o.redis.utils.RedisSyncQueueUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import static com.jzo2o.orders.base.constants.RedisConstants.RedisKey.ORERS_SEIZE_SYNC_QUEUE_NAME;

/**
 * 抢单服务实现类
 */
@Slf4j
@Service
public class OrdersSeizeServiceImpl extends ServiceImpl<OrdersSeizeMapper, OrdersSeize> implements IOrdersSeizeService {

    /**
     * 抢单Lua脚本：扣减库存，抢单成功将抢单结果写入同步队列
     */
    private static final DefaultRedisScript<Long> SEIZE_SCRIPT;

    static {
        SEIZE_SCRIPT = new DefaultRedisScript<>();
        SEIZE_SCRIPT.setScriptText(
                "local stock = redis.call('hincrby', KEYS[1], KEYS[2], -1) " +
                        "if stock < 0 then " +
                        "redis.call('hset', KEYS[1], KEYS[2], 0) " +
                        "return 0 " +
                        "end " +
                        "redis.call('hset', KEYS[3], KEYS[4], ARGV[1]) " +
                        "return 1");
        SEIZE_SCRIPT.setResultType(Long.class);
    }

    @Resource
    private OrdersMapper ordersMapper;
    @Resource
    private OrdersServeMapper ordersServeMapper;
    @Resource
    private ServeProviderSyncMapper serveProviderSyncMapper;
    @Resource
    private ServeProviderApi serveProviderApi;
    @Resource
    private ServeSkillApi serveSkillApi;
    @Resource
    private ElasticSearchTemplate elasticSearchTemplate;
    @Resource
    private RedisTemplate redisTemplate;
    @Resource
    private OrderStateMachine orderStateMachine;
    @Resource
    private DispatchProperties dispatchProperties;

    /**
     * 注入自身的代理对象, 用于调用加锁/事务方法(直接调用 this 不走代理, 切面不生效)
     */
    @Lazy
    @Autowired
    private IOrdersSeizeService owner;

    /**
     * 滚动查询抢单列表
     *
     * @param serveTypeId  服务类型id，可以为空
     * @param serveItemIds 服务项id列表，可以为空
     * @param sortBy       排序字段，滚动分页时为上一页最后一条的排序值
     * @return 抢单列表
     */
    @Override
    public List<OrdersSeizeListResDTO.OrdersSeize> queryForList(Long serveTypeId, List<Long> serveItemIds, Long sortBy) {
        //1.获取当前登录用户
        Long userId = UserContext.currentUserId();
        //2.获取服务人员或机构信息
        ServeProviderResDTO serveProviderResDTO = serveProviderApi.getDetail(userId);
        if (ObjectUtil.isNull(serveProviderResDTO)) {
            throw new ForbiddenOperationException("服务人员或机构不存在");
        }
        //3.设置分页大小，机构端和服务端展示数量不同
        int size = UserContext.currentUser().getUserType() == 3 ?
                dispatchProperties.getSeizeListDispalyNumOfInstitution() :
                dispatchProperties.getSeizeListDispalyNumOfServe();
        //4.获取当前用户技能列表，作为服务项筛选条件
        if (CollUtils.isEmpty(serveItemIds)) {
            serveItemIds = serveSkillApi.queryServeSkillListByServeProvider(userId, UserContext.currentUser().getUserType(), serveProviderResDTO.getCityCode());
        }
        final List<Long> serveItemIdsParam = serveItemIds;
        //5.构建查询条件
        SearchRequest.Builder builder = new SearchRequest.Builder();
        builder.index(EsIndexConstants.ORDERS_SEIZE);
        builder.query(queryBuilder -> queryBuilder.bool(boolQuery -> {
            //城市编码
            boolQuery.must(mustQuery -> mustQuery.term(termQuery -> termQuery.field(FieldConstants.CITY_CODE).value(serveProviderResDTO.getCityCode())));
            //服务类型
            if (ObjectUtil.isNotEmpty(serveTypeId)) {
                boolQuery.must(mustQuery -> mustQuery.term(termQuery -> termQuery.field(FieldConstants.SERVE_TYPE_ID).value(serveTypeId)));
            }
            //服务项（技能）
            if (CollUtils.isNotEmpty(serveItemIdsParam)) {
                boolQuery.must(mustQuery -> mustQuery.terms(termsQuery -> termsQuery.field(FieldConstants.SERVE_ITEM_ID).terms(termsValue -> termsValue.value(TermUtils.parse(serveItemIdsParam)))));
            }
            //滚动分页，查询排序字段小于指定值的数据
            if (ObjectUtil.isNotEmpty(sortBy)) {
                boolQuery.must(mustQuery -> mustQuery.range(rangeQuery -> rangeQuery.field(FieldConstants.SORT_BY).lt(JsonData.of(sortBy))));
            }
            //地理位置过滤，20km以内的订单
            boolQuery.filter(filterQuery -> filterQuery.geoDistance(geoDistanceQuery -> geoDistanceQuery
                    .field(FieldConstants.LOCATION)
                    .distance("20.0km")
                    .distanceType(GeoDistanceType.Arc)
                    .location(location -> location.text(serveProviderResDTO.getLon() + "," + serveProviderResDTO.getLat()))));
            return boolQuery;
        }));
        //6.按排序字段倒序，取分页大小条数
        builder.sort(sortBuilder -> sortBuilder.field(fieldSort -> fieldSort.field(FieldConstants.SORT_BY).order(SortOrder.Desc)));
        builder.size(size);
        //7.执行查询
        SearchResponse<OrdersSeizeESDoc> response = elasticSearchTemplate.opsForDoc().search(builder.build(), OrdersSeizeESDoc.class);
        List<OrdersSeizeESDoc> ordersSeizeESDocs = SearchResponseUtils.getResponse(response);
        //8.转换为返回结果
        return ordersSeizeESDocs.stream().map(ordersSeizeESDoc -> {
            OrdersSeizeListResDTO.OrdersSeize ordersSeize = new OrdersSeizeListResDTO.OrdersSeize();
            ordersSeize.setId(ordersSeizeESDoc.getId());
            ordersSeize.setServeItemName(ordersSeizeESDoc.getServeItemName());
            ordersSeize.setServeTypeId(ordersSeizeESDoc.getServeTypeId());
            ordersSeize.setServeTypeName(ordersSeizeESDoc.getServeTypeName());
            ordersSeize.setServeAddress(ordersSeizeESDoc.getServeAddress());
            ordersSeize.setServeItemImg(ordersSeizeESDoc.getServeItemImg());
            ordersSeize.setServeFee(ordersSeizeESDoc.getOrdersAmount());
            ordersSeize.setServeStartTime(DateUtils.parse(ordersSeizeESDoc.getServeStartTime(), DateUtils.DEFAULT_DATE_TIME_FORMAT));
            ordersSeize.setPurNum(ordersSeizeESDoc.getPurNum());
            return ordersSeize;
        }).collect(Collectors.toList());
    }

    /**
     * 抢单
     *
     * @param serveProviderId   服务人员或机构id
     * @param serveProviderType 服务人员或机构类型，2：服务人员，3：机构
     * @param id                抢单id
     */
    @Override
    @Lock(formatter = RedisConstants.RedisFormatter.SEIZE, time = RedisConstants.Ttl.DISPATCH_SEIZE_LOCK_TTL, waitTime = 1)
    public void seize(Long serveProviderId, Integer serveProviderType, Long id) {
        //1.检查订单是否在抢单池中
        OrdersSeize ordersSeize = this.getById(id);
        if (ObjectUtil.isNull(ordersSeize)) {
            throw new ForbiddenOperationException("抢单失败");
        }
        //2.检查订单状态为派单中
        Orders orders = ordersMapper.selectById(id);
        if (ObjectUtil.notEqual(orders.getOrdersStatus(), OrderStatusEnum.DISPATCHING.getCode())) {
            throw new ForbiddenOperationException("订单状态异常");
        }
        //3.执行Lua脚本扣减库存，并将抢单结果写入同步队列
        Long result = (Long) redisTemplate.execute(SEIZE_SCRIPT,
                Arrays.asList(
                        //库存key，hash结构
                        String.format(RedisConstants.RedisKey.ORDERS_RESOURCE_STOCK, RedisUtils.getCityIndex(ordersSeize.getCityCode())),
                        //订单id，库存hash的field
                        id.toString(),
                        //抢单同步队列key，hash结构
                        RedisSyncQueueUtils.getQueueRedisKey(ORERS_SEIZE_SYNC_QUEUE_NAME, (int) (id % 10)),
                        //订单id，同步队列hash的field
                        id.toString()),
                //抢单结果：服务者id,服务者类型,是否机器抢单
                serveProviderId + "," + serveProviderType + ",0");
        if (result == 0) {
            throw new ForbiddenOperationException("库存不足");
        }
    }

    /**
     * 抢单结果同步处理，生成服务单、更新订单状态、删除抢单池数据
     *
     * @param id                订单id
     * @param serveProviderId   服务人员或机构id
     * @param serveProviderType 服务人员或机构类型，2：服务人员，3：机构
     * @param isMachineSeize    是否机器抢单
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void seizeCommit(Long id, Long serveProviderId, Integer serveProviderType, Boolean isMachineSeize) {
        //1.查询抢单池数据，如果不存在直接返回（可能已被处理）
        OrdersSeize ordersSeize = this.getById(id);
        if (ObjectUtil.isNull(ordersSeize)) {
            return;
        }
        //2.查询订单信息
        Orders orders = ordersMapper.selectById(id);
        //3.生成服务单，机构抢到为待分配，服务人员抢到为待服务
        LocalDateTime now = DateUtils.now();
        OrdersServe ordersServe = new OrdersServe();
        ordersServe.setId(ordersSeize.getId())//任务id
                .setOrdersId(ordersSeize.getId())//订单id
                .setUserId(orders.getUserId())//下单用户id
                .setServeProviderId(serveProviderId)//服务人员或机构id
                .setServeProviderType(serveProviderType)//服务人员或机构类型
                .setOrdersOriginType(1)//订单来源类型，1：抢单
                .setCityCode(ordersSeize.getCityCode())//城市编码
                .setServeTypeId(ordersSeize.getServeTypeId())//服务分类id
                .setServeItemId(ordersSeize.getServeItemId())//服务项id
                .setServeItemImg(ordersSeize.getServeItemImg())//服务项图片
                .setServeStartTime(ordersSeize.getServeStartTime())//预约时间
                .setServeStatus(serveProviderType == 3 ?
                        ServeStatusEnum.NO_ALLOCATION.getStatus() ://机构：待分配
                        ServeStatusEnum.NO_SERVED.getStatus())//服务人员：待服务
                .setSettlementStatus(0)//不可结算
                .setOrdersAmount(orders.getRealPayAmount())//订单金额
                .setPurNum(ordersSeize.getPurNum())//购买数量
                .setSortBy(ordersSeize.getSortBy())//排序字段
                .setDisplay(1)//展示
                .setCreateTime(now)
                .setUpdateTime(now);
        ordersServeMapper.insert(ordersServe);
        //4.更新服务人员/机构的服务时间同步表，用于派单时的接单数上限和时间冲突过滤
        updateServeProviderSync(serveProviderId, ordersSeize);
        //5.订单状态机：派单成功，派单中->待服务
        orderStateMachine.changeStatus(orders.getUserId(), id.toString(), OrderStatusChangeEventEnum.DISPATCH, null);
        //6.删除抢单池数据
        this.removeById(id);
        //7.删除ES中抢单池数据
        elasticSearchTemplate.opsForDoc().batchDelete(EsIndexConstants.ORDERS_SEIZE, Arrays.asList(id));
        //8.删除Redis中该订单的库存
        String stockKey = String.format(RedisConstants.RedisKey.ORDERS_RESOURCE_STOCK, RedisUtils.getCityIndex(ordersSeize.getCityCode()));
        redisTemplate.opsForHash().delete(stockKey, id.toString());
    }

    /**
     * 更新服务人员/机构的服务时间同步表serve_provider_sync
     *
     * @param serveProviderId 服务人员或机构id
     * @param ordersSeize     抢单池数据
     */
    private void updateServeProviderSync(Long serveProviderId, OrdersSeize ordersSeize) {
        //服务时间，用于派单的时间冲突过滤
        int serveTime = ServeTimeUtils.getServeTimeInt(ordersSeize.getServeStartTime());
        ServeProviderSync serveProviderSync = serveProviderSyncMapper.selectById(serveProviderId);
        if (ObjectUtil.isNull(serveProviderSync)) {
            //没有记录则新增
            serveProviderSync = new ServeProviderSync();
            serveProviderSync.setId(serveProviderId);
            serveProviderSync.setServeTimes(CollUtils.newArrayList(serveTime));
            serveProviderSync.setAcceptanceNum(1);
            serveProviderSyncMapper.insert(serveProviderSync);
        } else {
            //有记录则追加服务时间，接单数加1
            serveProviderSync.getServeTimes().add(serveTime);
            serveProviderSync.setAcceptanceNum(serveProviderSync.getAcceptanceNum() + 1);
            serveProviderSyncMapper.updateById(serveProviderSync);
        }
    }
}
