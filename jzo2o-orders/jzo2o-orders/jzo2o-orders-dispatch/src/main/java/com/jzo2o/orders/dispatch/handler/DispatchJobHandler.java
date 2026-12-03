package com.jzo2o.orders.dispatch.handler;

import com.jzo2o.redis.constants.RedisSyncQueueConstants;
import com.jzo2o.redis.sync.SyncManager;
import com.jzo2o.orders.base.model.domain.OrdersDispatch;
import com.jzo2o.orders.dispatch.service.IDispatchService;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

import static com.jzo2o.orders.base.constants.RedisConstants.RedisKey.ORERS_DISPATCH_SYNC_QUEUE_NAME;

/**
 * 派单模块定时任务
 */
@Slf4j
@Component
public class DispatchJobHandler {

    @Resource
    private SyncManager syncManager;

    @Resource
    private IDispatchService ordersDispatchService;

    /**
     * 派单调度任务，将派单池中到期的订单派单
     */
    @XxlJob("dispatchDistributeJob")
    public void dispatchDistributeJob() {
        log.info("派单调度任务...");
        try {
            //1.查询派单池中到期待派的订单
            List<OrdersDispatch> ordersDispatches = ordersDispatchService.queryDispatchList();
            //2.逐一进行派单
            ordersDispatches.forEach(ordersDispatchService::dispatch);
        } catch (Exception e) {
            log.error("派单调度异常", e);
        }
    }

    /**
     * 派单结果同步任务，将Redis中派单成功的订单数据同步到数据库
     */
    @XxlJob("dispatchSyncJob")
    public void dispatchSyncJob() {
        log.info("派单结果同步任务...");
        try {
            //参数：同步队列名称，数据存储类型（hash），单条执行模式
            syncManager.start(ORERS_DISPATCH_SYNC_QUEUE_NAME,
                    RedisSyncQueueConstants.STORAGE_TYPE_HASH,
                    RedisSyncQueueConstants.MODE_SINGLE);
        } catch (Exception e) {
            log.error("派单结果同步异常", e);
        }
    }
}
