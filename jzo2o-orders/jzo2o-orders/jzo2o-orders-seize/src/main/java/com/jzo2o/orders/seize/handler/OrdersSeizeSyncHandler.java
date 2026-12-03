package com.jzo2o.orders.seize.handler;

import cn.hutool.core.bean.BeanUtil;
import com.jzo2o.canal.listeners.AbstractCanalRabbitMqMsgListener;
import com.jzo2o.common.expcetions.CommonException;
import com.jzo2o.common.model.Location;
import com.jzo2o.common.utils.DateUtils;
import com.jzo2o.es.core.ElasticSearchTemplate;
import com.jzo2o.orders.base.constants.EsIndexConstants;
import com.jzo2o.orders.base.constants.RedisConstants;
import com.jzo2o.orders.base.model.domain.OrdersSeize;
import com.jzo2o.orders.base.utils.RedisUtils;
import com.jzo2o.orders.seize.model.es.OrdersSeizeESDoc;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

/**
 * 抢单池数据同步处理器，监听canal发送的抢单池表变更消息，将数据同步到ES和Redis
 */
@Slf4j
@Component
public class OrdersSeizeSyncHandler extends AbstractCanalRabbitMqMsgListener<OrdersSeize> {

    @Resource
    private ElasticSearchTemplate elasticSearchTemplate;

    @Resource
    private RedisTemplate redisTemplate;

    /**
     * 监听canal发送的orders_seize表变更消息
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "canal-mq-jzo2o-orders-orders-seize"),
            exchange = @Exchange(name = "exchange.canal-jzo2o", type = ExchangeTypes.TOPIC),
            key = "canal-mq-jzo2o-orders-orders-seize"),
            concurrency = "1")
    public void onMessage(Message message) throws Exception {
        parseMsg(message);
    }

    @Override
    public void batchSave(List<OrdersSeize> data) {
        //1. 同步到ES（利用ES的地理坐标搜索实现按距离查询订单）
        List<OrdersSeizeESDoc> ordersSeizeESDocs = BeanUtil.copyToList(data, OrdersSeizeESDoc.class);
        ordersSeizeESDocs.forEach(doc -> {
            OrdersSeize seize = data.stream().filter(v -> v.getId().equals(doc.getId())).findFirst().orElse(null);
            //经纬度
            doc.setLocation(new Location(seize.getLon(), seize.getLat()));
            //服务时间，用于判断抢单时间冲突
            doc.setServeTime(com.jzo2o.orders.base.utils.ServeTimeUtils.getServeTimeInt(seize.getServeStartTime()));
            //服务开始时间格式化为 yyyy-MM-dd HH:mm:ss
            doc.setServeStartTime(DateUtils.format(seize.getServeStartTime(), DateUtils.DEFAULT_DATE_TIME_FORMAT));
            //关键字
            doc.setKeyWords(seize.getServeItemName() + "," + seize.getServeAddress());
        });
        if (!elasticSearchTemplate.opsForDoc().batchUpsert(EsIndexConstants.ORDERS_SEIZE, ordersSeizeESDocs)) {
            throw new CommonException("抢单池数据同步ES失败");
        }

        //2. 同步库存到Redis，抢单时在Redis中扣减库存
        data.forEach(ordersSeize -> {
            String key = String.format(RedisConstants.RedisKey.ORDERS_RESOURCE_STOCK, RedisUtils.getCityIndex(ordersSeize.getCityCode()));
            redisTemplate.opsForHash().put(key, ordersSeize.getId().toString(), ordersSeize.getPurNum());
        });
    }

    @Override
    public void batchDelete(List<Long> ids) {
        //删除ES中抢单池数据
        elasticSearchTemplate.opsForDoc().batchDelete(EsIndexConstants.ORDERS_SEIZE, ids);
    }
}
