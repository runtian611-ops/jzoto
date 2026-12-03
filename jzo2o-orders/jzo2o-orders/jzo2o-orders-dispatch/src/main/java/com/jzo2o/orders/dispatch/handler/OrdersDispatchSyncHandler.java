package com.jzo2o.orders.dispatch.handler;

import com.jzo2o.canal.listeners.AbstractCanalRabbitMqMsgListener;
import com.jzo2o.orders.base.constants.RedisConstants;
import com.jzo2o.orders.base.model.domain.OrdersDispatch;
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
 * 派单池同步处理器，监听canal发送的orders_dispatch表变更消息，将派单池数据同步到Redis的zset
 * value为订单id，score为进入派单池的时间
 */
@Slf4j
@Component
public class OrdersDispatchSyncHandler extends AbstractCanalRabbitMqMsgListener<OrdersDispatch> {

    @Resource
    private RedisTemplate redisTemplate;

    /**
     * 监听canal发送的orders_dispatch表变更消息
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "canal-mq-jzo2o-orders-orders-dispatch"),
            exchange = @Exchange(name = "exchange.canal-jzo2o", type = ExchangeTypes.TOPIC),
            key = "canal-mq-jzo2o-orders-orders-dispatch"),
            concurrency = "1")
    public void onMessage(Message message) throws Exception {
        parseMsg(message);
    }

    @Override
    public void batchSave(List<OrdersDispatch> data) {
        //同步到Redis的zset，value为订单id，score为进入派单池的时间
        data.forEach(ordersDispatch -> {
            redisTemplate.opsForZSet().add(RedisConstants.RedisKey.DISPATCH_LIST,
                    ordersDispatch.getId().toString(),
                    System.currentTimeMillis());
        });
    }

    @Override
    public void batchDelete(List<Long> ids) {
        //从zset中删除派单池数据
        ids.forEach(id -> {
            redisTemplate.opsForZSet().remove(RedisConstants.RedisKey.DISPATCH_LIST, id.toString());
        });
    }
}
