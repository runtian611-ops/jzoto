package com.jzo2o.orders.seize.config;

import com.jzo2o.redis.constants.RedisSyncQueueConstants;
import com.jzo2o.redis.sync.SyncManager;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.annotation.Configuration;

import javax.annotation.Resource;

import static com.jzo2o.orders.base.constants.RedisConstants.RedisKey.ORERS_SEIZE_SYNC_QUEUE_NAME;

/**
 * 抢单模块配置
 */
@Configuration
public class OrdersSeizeConfiguration implements ApplicationListener<ApplicationReadyEvent> {

    @Resource
    private SyncManager syncManager;

    /**
     * 服务启动完成后开启抢单结果同步队列，将Redis中抢单成功的订单数据同步到数据库
     */
    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        syncManager.start(ORERS_SEIZE_SYNC_QUEUE_NAME, RedisSyncQueueConstants.STORAGE_TYPE_HASH, RedisSyncQueueConstants.MODE_SINGLE);
    }
}
