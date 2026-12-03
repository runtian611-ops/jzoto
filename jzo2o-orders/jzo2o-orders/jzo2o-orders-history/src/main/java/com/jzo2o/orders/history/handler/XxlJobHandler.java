package com.jzo2o.orders.history.handler;

import com.jzo2o.orders.history.service.IHistoryOrdersService;
import com.jzo2o.orders.history.service.IOrdersStatisticsService;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

/**
 * 历史订单模块定时任务
 */
@Slf4j
@Component
public class XxlJobHandler {

    @Resource
    private IHistoryOrdersService historyOrdersService;

    @Resource
    private IOrdersStatisticsService ordersStatisticsService;

    /**
     * 每日历史订单迁移任务，将同步表中sort_time小于等于昨天的数据迁移到历史订单表
     */
    @XxlJob("migrateHistoryOrders")
    public void migrateHistoryOrders() {
        log.info("历史订单迁移任务...");
        try {
            historyOrdersService.migrateHistoryOrders();
        } catch (Exception e) {
            log.error("历史订单迁移异常", e);
        }
    }

    /**
     * 每日订单统计任务，统计近15天订单数据写入orders_statistics表
     */
    @XxlJob("statAndSaveDataForDay")
    public void statAndSaveDataForDay() {
        log.info("每日订单统计任务...");
        try {
            ordersStatisticsService.statAndSaveDataForDay();
        } catch (Exception e) {
            log.error("每日订单统计异常", e);
        }
    }
}
