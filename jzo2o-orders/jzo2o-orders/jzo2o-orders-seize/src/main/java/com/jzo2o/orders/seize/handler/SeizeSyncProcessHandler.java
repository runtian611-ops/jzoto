package com.jzo2o.orders.seize.handler;

import com.jzo2o.redis.handler.SyncProcessHandler;
import com.jzo2o.redis.model.SyncMessage;
import com.jzo2o.orders.seize.service.IOrdersSeizeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

import static com.jzo2o.orders.base.constants.RedisConstants.RedisKey.ORERS_SEIZE_SYNC_QUEUE_NAME;

/**
 * 抢单结果同步处理器，将Redis抢单同步队列中抢单成功的订单同步到数据库
 */
@Slf4j
@Component(ORERS_SEIZE_SYNC_QUEUE_NAME)
public class SeizeSyncProcessHandler implements SyncProcessHandler<String> {

    @Resource
    private IOrdersSeizeService ordersSeizeService;

    @Override
    public void batchProcess(List<SyncMessage<String>> datas) {
        for (SyncMessage<String> data : datas) {
            singleProcess(data);
        }
    }

    @Override
    public void singleProcess(SyncMessage<String> datas) {
        //解析抢单结果，格式：服务者id,服务者类型,是否机器抢单
        String[] msg = datas.getValue().toString().split(",");
        long serveProviderId = Long.parseLong(msg[0]);
        int serveProviderType = Integer.parseInt(msg[1]);
        boolean isMachineSeize = msg[2].equals("1");
        log.debug("抢单结果同步，订单id:{}，服务者id:{}，服务者类型:{}", datas.getKey(), serveProviderId, serveProviderType);
        //同步抢单结果
        ordersSeizeService.seizeCommit(Long.parseLong(datas.getKey()), serveProviderId, serveProviderType, isMachineSeize);
    }
}
