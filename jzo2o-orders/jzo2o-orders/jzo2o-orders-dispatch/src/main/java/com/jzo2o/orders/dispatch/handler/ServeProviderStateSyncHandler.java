package com.jzo2o.orders.dispatch.handler;

import cn.hutool.core.bean.BeanUtil;
import com.jzo2o.canal.listeners.AbstractCanalRabbitMqMsgListener;
import com.jzo2o.common.expcetions.CommonException;
import com.jzo2o.common.utils.JsonUtils;
import com.jzo2o.es.core.ElasticSearchTemplate;
import com.jzo2o.orders.base.constants.EsIndexConstants;
import com.jzo2o.orders.base.constants.RedisConstants;
import com.jzo2o.orders.base.model.domain.ServeProviderInfo;
import com.jzo2o.orders.base.model.domain.ServeProviderSync;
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
 * 服务者状态同步处理器，监听canal发送的orders库serve_provider_sync表变更消息，
 * 将服务者的接单数和服务时间同步到Redis和ES
 */
@Slf4j
@Component
public class ServeProviderStateSyncHandler extends AbstractCanalRabbitMqMsgListener<ServeProviderSync> {

    @Resource
    private RedisTemplate redisTemplate;

    @Resource
    private ElasticSearchTemplate elasticSearchTemplate;

    /**
     * 监听canal发送的serve_provider_sync表变更消息
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(name = "canal-mq-jzo2o-orders-serve-provider"),
            exchange = @Exchange(name = "exchange.canal-jzo2o", type = ExchangeTypes.TOPIC),
            key = "canal-mq-jzo2o-orders-serve-provider"),
            concurrency = "1")
    public void onMessage(Message message) throws Exception {
        parseMsg(message);
    }

    @Override
    public void batchSave(List<ServeProviderSync> data) {
        data.forEach(serveProviderSync -> {
            //1.同步服务者状态到Redis，hash key格式：PROVIDER:SERVE_STATE:{序号}
            String key = String.format(RedisConstants.RedisKey.SERVE_PROVIDER_STATE, serveProviderSync.getId() % 10);
            //服务时间列表
            redisTemplate.opsForHash().put(key, serveProviderSync.getId() + "_times", JsonUtils.toJsonStr(serveProviderSync.getServeTimes()));
            //接单数
            redisTemplate.opsForHash().put(key, serveProviderSync.getId() + "_num", serveProviderSync.getAcceptanceNum());
        });

        //2.同步服务者状态到ES，serve_provider_info索引中只更新接单数和服务时间字段
        List<ServeProviderInfo> serveProviderInfos = BeanUtil.copyToList(data, ServeProviderInfo.class);
        if (!elasticSearchTemplate.opsForDoc().batchUpsert(EsIndexConstants.SERVER_PROVIDER_INFO, serveProviderInfos)) {
            throw new CommonException("服务者状态同步ES失败");
        }
    }

    @Override
    public void batchDelete(List<Long> ids) {
        elasticSearchTemplate.opsForDoc().batchDelete(EsIndexConstants.SERVER_PROVIDER_INFO, ids);
    }
}
