package com.jzo2o.orders.dispatch.handler;

import com.jzo2o.redis.handler.SyncProcessHandler;
import com.jzo2o.redis.model.SyncMessage;
import com.jzo2o.orders.dispatch.service.IDispatchService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

import static com.jzo2o.orders.base.constants.RedisConstants.RedisKey.ORERS_DISPATCH_SYNC_QUEUE_NAME;

/**
 * 派单结果同步处理器，将Redis派单同步队列中派单成功的订单同步到数据库
 */
@Slf4j
@Component(ORERS_DISPATCH_SYNC_QUEUE_NAME)
public class DispatchSyncProcessHandler implements SyncProcessHandler<String> {

    @Resource
    private IDispatchService ordersDispatchService;

    @Override
    public void batchProcess(List<SyncMessage<String>> datas) {
        for (SyncMessage<String> data : datas) {
            singleProcess(data);
        }
    }

    @Override
    public void singleProcess(SyncMessage<String> datas) {
        //解析派单结果，格式：服务者id,服务者类型,是否机器派单
        String[] msg = datas.getValue().toString().split(",");
        long serveProviderId = Long.parseLong(msg[0]);
        int serveProviderType = Integer.parseInt(msg[1]);
        log.debug("派单结果同步，订单id:{}，服务者id:{}，服务者类型:{}", datas.getKey(), serveProviderId, serveProviderType);
        //同步派单结果
        ordersDispatchService.dispatchCommit(Long.parseLong(datas.getKey()), serveProviderId, serveProviderType);
    }
}
