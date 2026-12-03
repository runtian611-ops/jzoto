package com.jzo2o.orders.seize.handler;

import com.jzo2o.redis.constants.RedisSyncQueueConstants;
import com.jzo2o.redis.sync.SyncManager;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

import static com.jzo2o.orders.base.constants.RedisConstants.RedisKey.ORERS_SEIZE_SYNC_QUEUE_NAME;

/**
 * 抢单模块定时任务
 */
@Slf4j
@Component
public class SeizeJobHandler {

    @Resource
    private SyncManager syncManager;

    /**
     * 抢单结果同步任务，将Redis中抢单成功的订单数据同步到数据库
     */
    @XxlJob("seizeSyncJob")
    public void seizeSyncJob() {
        log.info("抢单结果同步任务...");
        try {
            //参数：同步队列名称，数据存储类型（hash），单条执行模式
            syncManager.start(ORERS_SEIZE_SYNC_QUEUE_NAME,
                    RedisSyncQueueConstants.STORAGE_TYPE_HASH,
                    RedisSyncQueueConstants.MODE_SINGLE);
        } catch (Exception e) {
            log.error("抢单结果同步异常", e);
        }
    }
}
