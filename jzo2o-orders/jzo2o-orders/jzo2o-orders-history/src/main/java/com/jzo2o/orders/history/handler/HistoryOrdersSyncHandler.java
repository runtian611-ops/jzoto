package com.jzo2o.orders.history.handler;

import com.jzo2o.canal.listeners.AbstractCanalRabbitMqMsgListener;
import com.jzo2o.orders.base.model.domain.HistoryOrdersSync;
import com.jzo2o.orders.history.service.IHistoryOrdersService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

/**
 * 历史订单同步处理器，监听canal发送的orders库history_orders_sync表变更消息，
 * 将待迁移的订单数据写入历史订单库jzo2o-orders-history的history_orders_sync表
 */
@Slf4j
@Component
public class HistoryOrdersSyncHandler extends AbstractCanalRabbitMqMsgListener<HistoryOrdersSync> {

    @Resource
    private IHistoryOrdersService historyOrdersService;

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "canal-mq-jzo2o-orders-history_orders_sync"),
            exchange = @Exchange(name = "exchange.canal-jzo2o", type = ExchangeTypes.TOPIC),
            key = "canal-mq-jzo2o-orders-history_orders_sync"),
            concurrency = "1")
    public void onMessage(Message message) throws Exception {
        parseMsg(message);
    }

    @Override
    public void batchSave(List<HistoryOrdersSync> data) {
        //写入历史订单库的history_orders_sync表
        historyOrdersService.saveHistoryOrdersSync(data);
    }

    @Override
    public void batchDelete(List<Long> ids) {
        //订单库中同步表数据删除，历史订单库中同步表数据也删除
        historyOrdersService.deleteHistoryOrdersSync(ids);
    }
}
