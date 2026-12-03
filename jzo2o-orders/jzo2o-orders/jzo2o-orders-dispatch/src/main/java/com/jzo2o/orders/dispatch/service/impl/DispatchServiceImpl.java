package com.jzo2o.orders.dispatch.service.impl;

import cn.hutool.core.util.ObjectUtil;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.GeoDistanceType;
import co.elastic.clients.elasticsearch._types.GeoLocation;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.jzo2o.common.utils.CollUtils;
import com.jzo2o.common.utils.DateUtils;
import com.jzo2o.es.core.ElasticSearchTemplate;
import com.jzo2o.es.utils.TermUtils;
import com.jzo2o.orders.base.config.OrderStateMachine;
import com.jzo2o.orders.base.constants.EsIndexConstants;
import com.jzo2o.orders.base.constants.FieldConstants;
import com.jzo2o.orders.base.constants.RedisConstants;
import com.jzo2o.orders.base.enums.OrderStatusChangeEventEnum;
import com.jzo2o.orders.base.enums.ServeStatusEnum;
import com.jzo2o.orders.base.mapper.OrdersDispatchMapper;
import com.jzo2o.orders.base.mapper.OrdersMapper;
import com.jzo2o.orders.base.mapper.OrdersServeMapper;
import com.jzo2o.orders.base.mapper.ServeProviderSyncMapper;
import com.jzo2o.orders.base.model.domain.Orders;
import com.jzo2o.orders.base.model.domain.OrdersDispatch;
import com.jzo2o.orders.base.model.domain.OrdersServe;
import com.jzo2o.orders.base.model.domain.ServeProviderInfo;
import com.jzo2o.orders.base.model.domain.ServeProviderSync;
import com.jzo2o.orders.base.utils.RedisUtils;
import com.jzo2o.orders.base.utils.ServeTimeUtils;
import com.jzo2o.orders.dispatch.model.dto.ServeProviderDTO;
import com.jzo2o.orders.dispatch.rules.IDispatchRule;
import com.jzo2o.orders.dispatch.service.IDispatchService;
import com.jzo2o.orders.dispatch.strategys.DistanceStrategyImpl;
import com.jzo2o.orders.dispatch.strategys.IProcessStrategy;
import com.jzo2o.redis.utils.RedisSyncQueueUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static com.jzo2o.orders.base.constants.RedisConstants.RedisKey.ORERS_DISPATCH_SYNC_QUEUE_NAME;

/**
 * 派单服务实现类
 */
@Slf4j
@Service
public class DispatchServiceImpl extends ServiceImpl<OrdersDispatchMapper, OrdersDispatch> implements IDispatchService {

    /**
     * 派单连续失败次数达到该值则转人工
     */
    private static final int DISPATCH_FAILD_MAX_TIMES = 5;

    /**
     * 派单失败后下次派单的间隔（分钟）
     */
    private static final long DISPATCH_RETRY_INTERVAL_MINUTES = 3;

    @Resource
    private OrdersMapper ordersMapper;
    @Resource
    private OrdersServeMapper ordersServeMapper;
    @Resource
    private ServeProviderSyncMapper serveProviderSyncMapper;
    @Resource
    private RedisTemplate redisTemplate;
    @Resource
    private ElasticSearchTemplate elasticSearchTemplate;
    @Resource
    private IDispatchRule dispatchRule;
    @Resource
    private OrderStateMachine orderStateMachine;

    /**
     * 查询派单池中到期待派的订单
     *
     * @return 到期的派单池订单列表
     */
    @Override
    public List<OrdersDispatch> queryDispatchList() {
        long now = Instant.now().getEpochSecond();
        //查询zset中score小于当前时间的数据，即到期需要派单的订单
        List<OrdersDispatch> ordersDispatches = new ArrayList<>();
        Set<org.springframework.data.redis.core.ZSetOperations.TypedTuple<String>> tuples =
                redisTemplate.opsForZSet().rangeByScoreWithScores(RedisConstants.RedisKey.DISPATCH_LIST, 0, now, 0, 100);
        if (CollUtils.isEmpty(tuples)) {
            return ordersDispatches;
        }
        tuples.forEach(tuple -> {
            Long ordersId = Long.parseLong(tuple.getValue());
            OrdersDispatch ordersDispatch = this.getById(ordersId);
            //派单池中不存在（可能已被处理），从zset中移除
            if (ObjectUtil.isNull(ordersDispatch)) {
                redisTemplate.opsForZSet().remove(RedisConstants.RedisKey.DISPATCH_LIST, ordersId.toString());
                return;
            }
            //已转人工的订单不再机器派单
            if (ObjectUtil.equal(ordersDispatch.getIsTransferManual(), 1)) {
                return;
            }
            ordersDispatches.add(ordersDispatch);
        });
        return ordersDispatches;
    }

    /**
     * 派单，为订单挑选合适的服务者，派单成功写入派单结果同步队列，失败则转人工或延期重试
     *
     * @param ordersDispatch 派单池订单
     */
    @Override
    public void dispatch(OrdersDispatch ordersDispatch) {
        Long id = ordersDispatch.getId();
        //1.从ES查询候选服务者：城市、技能匹配，接单开关开启，已完成设置，状态正常，20km以内，按距离升序
        List<ServeProviderDTO> serveProviderDTOS = queryServeProviderList(ordersDispatch);
        //2.过滤规则：过滤掉接单数达上限和服务时间冲突的服务者
        List<ServeProviderDTO> filtered = dispatchRule.filter(serveProviderDTOS, ordersDispatch.getPurNum(), ordersDispatch.getServeStartTime());
        //3.策略选人：默认距离优先策略（距离相同再判断接单数），多个高优先级随机选择一个
        IProcessStrategy processStrategy = new DistanceStrategyImpl();
        ServeProviderDTO serveProviderDTO = processStrategy.getPrecedenceServeProvider(filtered);
        if (ObjectUtil.isNull(serveProviderDTO)) {
            //4.派单失败处理：失败计数+1，达到次数上限转人工，否则3分钟后重试
            handleDispatchFail(ordersDispatch);
            return;
        }
        log.debug("订单{}派单成功，服务者id:{}", id, serveProviderDTO.getId());
        //5.派单成功：将派单结果写入同步队列，格式：服务者id,服务者类型,机器派单
        String syncQueueKey = RedisSyncQueueUtils.getQueueRedisKey(ORERS_DISPATCH_SYNC_QUEUE_NAME, (int) (id % 10));
        redisTemplate.opsForHash().put(syncQueueKey, id.toString(),
                serveProviderDTO.getId() + "," + serveProviderDTO.getServeProviderType() + ",1");
        //6.从zset派单池中移除该订单
        redisTemplate.opsForZSet().remove(RedisConstants.RedisKey.DISPATCH_LIST, id.toString());
        //7.删除派单失败计数
        redisTemplate.delete(String.format(RedisConstants.RedisKey.ORDERS_DISPATCH_FAILD_TIMES,
                RedisUtils.getCityIndex(ordersDispatch.getCityCode()), id));
    }

    /**
     * 派单失败处理：连续失败达到次数上限转人工，否则3分钟后再次派单
     *
     * @param ordersDispatch 派单池订单
     */
    private void handleDispatchFail(OrdersDispatch ordersDispatch) {
        Long id = ordersDispatch.getId();
        String faildTimesKey = String.format(RedisConstants.RedisKey.ORDERS_DISPATCH_FAILD_TIMES,
                RedisUtils.getCityIndex(ordersDispatch.getCityCode()), id);
        Integer faildTimes = (Integer) redisTemplate.opsForValue().get(faildTimesKey);
        faildTimes = faildTimes == null ? 0 : faildTimes;
        faildTimes++;
        if (faildTimes >= DISPATCH_FAILD_MAX_TIMES) {
            //连续派单失败达到次数上限，转人工，从zset派单池移除
            log.debug("订单{}连续派单失败{}次，转人工", id, faildTimes);
            OrdersDispatch update = new OrdersDispatch();
            update.setId(id);
            update.setIsTransferManual(1);
            update.setUpdateTime(DateUtils.now());
            this.updateById(update);
            redisTemplate.opsForZSet().remove(RedisConstants.RedisKey.DISPATCH_LIST, id.toString());
        } else {
            //记录失败次数，score加3分钟，3分钟后再次派单
            log.debug("订单{}派单失败{}次，{}分钟后重试", id, faildTimes, DISPATCH_RETRY_INTERVAL_MINUTES);
            redisTemplate.opsForValue().set(faildTimesKey, faildTimes);
            long nextTime = Instant.now().plusSeconds(DISPATCH_RETRY_INTERVAL_MINUTES * 60).getEpochSecond();
            redisTemplate.opsForZSet().add(RedisConstants.RedisKey.DISPATCH_LIST, id.toString(), nextTime);
        }
    }

    /**
     * 从ES查询候选服务者
     *
     * @param ordersDispatch 派单池订单
     * @return 候选服务者列表
     */
    private List<ServeProviderDTO> queryServeProviderList(OrdersDispatch ordersDispatch) {
        SearchRequest.Builder builder = new SearchRequest.Builder();
        builder.index(EsIndexConstants.SERVER_PROVIDER_INFO);
        builder.query(queryBuilder -> queryBuilder.bool(boolQuery -> {
            //城市编码
            boolQuery.must(mustQuery -> mustQuery.term(termQuery -> termQuery.field(FieldConstants.CITY_CODE).value(ordersDispatch.getCityCode())));
            //服务项（技能）
            boolQuery.must(mustQuery -> mustQuery.terms(termsQuery -> termsQuery.field("serve_item_ids")
                    .terms(termsValue -> termsValue.value(TermUtils.parse(Arrays.asList(ordersDispatch.getServeItemId()))))));
            //接单开关开启
            boolQuery.must(mustQuery -> mustQuery.term(termQuery -> termQuery.field("pick_up").value(1)));
            //已完成首次设置
            boolQuery.must(mustQuery -> mustQuery.term(termQuery -> termQuery.field("setting_status").value(1)));
            //状态正常，0：正常，1：冻结
            boolQuery.must(mustQuery -> mustQuery.term(termQuery -> termQuery.field("status").value(0)));
            //服务者类型：服务人员和机构
            boolQuery.must(mustQuery -> mustQuery.terms(termsQuery -> termsQuery.field("serve_provider_type")
                    .terms(termsValue -> termsValue.value(Arrays.asList(FieldValue.of(2), FieldValue.of(3))))));
            //地理位置过滤，20km以内
            boolQuery.filter(filterQuery -> filterQuery.geoDistance(geoDistanceQuery -> geoDistanceQuery
                    .field(FieldConstants.LOCATION)
                    .distance("20.0km")
                    .distanceType(GeoDistanceType.Arc)
                    .location(location -> location.text(ordersDispatch.getLon() + "," + ordersDispatch.getLat()))));
            return boolQuery;
        }));
        //按距离升序
        builder.sort(sortBuilder -> sortBuilder.geoDistance(geoDistanceSort -> geoDistanceSort
                .field(FieldConstants.LOCATION)
                .location(GeoLocation.of(location -> location.text(ordersDispatch.getLon() + "," + ordersDispatch.getLat())))
                .order(SortOrder.Asc)));
        builder.size(100);
        SearchResponse<ServeProviderInfo> response = elasticSearchTemplate.opsForDoc().search(builder.build(), ServeProviderInfo.class);
        if (response == null || response.hits() == null || CollUtils.isEmpty(response.hits().hits())) {
            return CollUtils.emptyList();
        }
        //将查询结果转换为ServeProviderDTO，距离从sort中获取
        return response.hits().hits().stream().map(hit -> {
            ServeProviderInfo serveProviderInfo = hit.source();
            //sort中的第一个值为距离（ES返回的sort值为字符串）
            double distance = hit.sort().isEmpty() ? 0 : Double.parseDouble(hit.sort().get(0));
            return ServeProviderDTO.builder()
                    .id(serveProviderInfo.getId())
                    .serveProviderType(serveProviderInfo.getServeProviderType())
                    .cityCode(serveProviderInfo.getCityCode())
                    .acceptanceDistance(distance)
                    .acceptanceNum(serveProviderInfo.getAcceptanceNum())
                    .serveTimes(serveProviderInfo.getServeTimes())
                    .build();
        }).collect(Collectors.toList());
    }

    /**
     * 派单结果同步处理，生成服务单、更新订单状态、删除派单池数据
     *
     * @param id                订单id
     * @param serveProviderId   服务人员或机构id
     * @param serveProviderType 服务人员或机构类型，2：服务人员，3：机构
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void dispatchCommit(Long id, Long serveProviderId, Integer serveProviderType) {
        //1.查询派单池数据，如果不存在直接返回（可能已被处理）
        OrdersDispatch ordersDispatch = this.getById(id);
        if (ObjectUtil.isNull(ordersDispatch)) {
            return;
        }
        //2.查询订单信息
        Orders orders = ordersMapper.selectById(id);
        //3.生成服务单，派给机构为待分配，派给服务人员为待服务
        LocalDateTime now = DateUtils.now();
        OrdersServe ordersServe = new OrdersServe();
        ordersServe.setId(ordersDispatch.getId())//任务id
                .setOrdersId(ordersDispatch.getId())//订单id
                .setUserId(orders.getUserId())//下单用户id
                .setServeProviderId(serveProviderId)//服务人员或机构id
                .setServeProviderType(serveProviderType)//服务人员或机构类型
                .setOrdersOriginType(2)//订单来源类型，2：派单
                .setCityCode(ordersDispatch.getCityCode())//城市编码
                .setServeTypeId(ordersDispatch.getServeTypeId())//服务分类id
                .setServeItemId(ordersDispatch.getServeItemId())//服务项id
                .setServeItemImg(ordersDispatch.getServeItemImg())//服务项图片
                .setServeStartTime(ordersDispatch.getServeStartTime())//预约时间
                .setServeStatus(serveProviderType == 3 ?
                        ServeStatusEnum.NO_ALLOCATION.getStatus() ://机构：待分配
                        ServeStatusEnum.NO_SERVED.getStatus())//服务人员：待服务
                .setSettlementStatus(0)//不可结算
                .setOrdersAmount(orders.getRealPayAmount())//订单金额
                .setPurNum(ordersDispatch.getPurNum())//购买数量
                .setSortBy(DateUtils.toEpochMilli(ordersDispatch.getServeStartTime()) + ordersDispatch.getId() % 100000)//排序字段
                .setDisplay(1)//展示
                .setCreateTime(now)
                .setUpdateTime(now);
        ordersServeMapper.insert(ordersServe);
        //4.更新服务人员/机构的服务时间同步表，用于后续派单的接单数上限和时间冲突过滤
        updateServeProviderSync(serveProviderId, ordersDispatch.getServeStartTime());
        //5.订单状态机：派单成功，派单中->待服务
        orderStateMachine.changeStatus(orders.getUserId(), id.toString(), OrderStatusChangeEventEnum.DISPATCH, null);
        //6.删除派单池数据
        this.removeById(id);
        //7.从zset派单池中移除该订单
        redisTemplate.opsForZSet().remove(RedisConstants.RedisKey.DISPATCH_LIST, id.toString());
    }

    /**
     * 更新服务人员/机构的服务时间同步表serve_provider_sync
     *
     * @param serveProviderId 服务人员或机构id
     * @param serveStartTime  预约时间
     */
    private void updateServeProviderSync(Long serveProviderId, LocalDateTime serveStartTime) {
        //服务时间，用于派单的时间冲突过滤
        int serveTime = ServeTimeUtils.getServeTimeInt(serveStartTime);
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
