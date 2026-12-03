package com.jzo2o.orders.history.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.jzo2o.orders.history.model.domain.OrdersStatistics;
import com.jzo2o.orders.history.model.dto.response.OrdersStatisticsExcelDTO;

import java.util.List;

/**
 * 订单统计服务类
 */
public interface IOrdersStatisticsService extends IService<OrdersStatistics> {

    /**
     * 每日订单统计任务，统计历史订单同步表中15天之前到今天的订单数据，写入orders_statistics表
     */
    void statAndSaveDataForDay();

    /**
     * 运营端首页查询统计数据
     *
     * @return 统计数据列表
     */
    List<OrdersStatistics> homePage();

    /**
     * 查询统计报表数据
     *
     * @return 统计数据列表
     */
    List<OrdersStatistics> queryList();
}
