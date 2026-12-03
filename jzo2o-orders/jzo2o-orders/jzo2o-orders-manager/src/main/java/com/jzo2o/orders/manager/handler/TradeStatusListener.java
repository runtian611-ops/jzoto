package com.jzo2o.orders.manager.handler;

import com.jzo2o.common.model.msg.TradeStatusMsg;
import com.jzo2o.orders.manager.service.IOrdersCreateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

import static com.jzo2o.common.constants.MqConstants.Exchanges.TRADE;
import static com.jzo2o.common.constants.MqConstants.Queues.ORDERS_TRADE_UPDATE_STATUS;
import static com.jzo2o.common.constants.MqConstants.RoutingKeys.TRADE_UPDATE_STATUS;

/**
 * 支付结果状态监听
 */
@Slf4j
@Component
public class TradeStatusListener {

    @Resource
    private IOrdersCreateService ordersCreateService;

    /**
     * 监听支付结果状态消息
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = ORDERS_TRADE_UPDATE_STATUS),
            exchange = @Exchange(name = TRADE, type = ExchangeTypes.TOPIC),
            key = TRADE_UPDATE_STATUS),
            concurrency = "1")
    public void listenTradeUpdateStatusMsg(List<TradeStatusMsg> tradeStatusMsgList) {
        log.info("监听到交易状态消息：{}", tradeStatusMsgList);
        if (tradeStatusMsgList == null || tradeStatusMsgList.isEmpty()) {
            return;
        }
        //支付成功处理（变更订单状态 + 订单分流）
        tradeStatusMsgList.forEach(msg -> ordersCreateService.paySuccess(msg));
    }
}
