package com.jzo2o.orders.history.service.impl;

import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.jzo2o.common.utils.CollUtils;
import com.jzo2o.orders.history.mapper.OrdersStatisticsMapper;
import com.jzo2o.orders.history.model.domain.OrdersStatistics;
import com.jzo2o.orders.history.service.IOrdersStatisticsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * <p>
 * 订单统计服务实现类
 * </p>
 *
 * @author itcast
 */
@Slf4j
@Service
public class OrdersStatisticsServiceImpl extends ServiceImpl<OrdersStatisticsMapper, OrdersStatistics> implements IOrdersStatisticsService {

    /**
     * 统计天数
     */
    private static final int STAT_DAYS = 15;

    /**
     * 每日订单统计任务，统计历史订单同步表中15天之前到今天的订单数据，写入orders_statistics表
     */
    @Override
    public void statAndSaveDataForDay() {
        //1.统计起始日期：15天之前，格式：yyyyMMdd
        int day = Integer.parseInt(LocalDate.now().minusDays(STAT_DAYS).format(DateTimeFormatter.ofPattern("yyyyMMdd")));
        //2.按天统计history_orders_sync中的订单数据
        List<OrdersStatistics> statisticsList = baseMapper.selectDayStatistics(day);
        if (CollUtils.isEmpty(statisticsList)) {
            log.info("统计任务结束，无统计数据");
            return;
        }
        //3.删除原有统计数据（统计任务重复执行时覆盖结果），保存最新统计结果
        statisticsList.forEach(statistics -> {
            //计算订单总数 = 有效订单数 + 取消订单数 + 关闭订单数
            statistics.setOrdersTotalNum(statistics.getEffectiveOrderNum() + statistics.getCancelOrderNum() + statistics.getCloseOrderNum());
            //计算单均价 = 有效订单总额 / 有效订单数
            if (ObjectUtil.isNotEmpty(statistics.getEffectiveOrderNum()) && statistics.getEffectiveOrderNum() > 0) {
                statistics.setAvgPrice(statistics.getEffectiveOrderTotalAmount()
                        .divide(new BigDecimal(statistics.getEffectiveOrderNum()), 2, RoundingMode.HALF_UP));
            } else {
                statistics.setAvgPrice(BigDecimal.ZERO);
            }
        });
        //先删除再保存，保证幂等
        statisticsList.forEach(statistics -> this.getBaseMapper().delete(Wrappers.<OrdersStatistics>lambdaQuery()
                .eq(OrdersStatistics::getStatTime, statistics.getStatTime())));
        statisticsList.forEach(this::save);
        log.info("统计任务结束，统计日期数量：{}", statisticsList.size());
    }

    /**
     * 运营端首页查询统计数据
     *
     * @return 统计数据列表
     */
    @Override
    public List<OrdersStatistics> homePage() {
        //查询近15天的统计数据，按统计日期倒序
        return this.list(Wrappers.<OrdersStatistics>lambdaQuery()
                .orderByDesc(OrdersStatistics::getStatTime)
                .last("limit " + STAT_DAYS));
    }

    /**
     * 查询统计报表数据
     *
     * @return 统计数据列表
     */
    @Override
    public List<OrdersStatistics> queryList() {
        return this.list(Wrappers.<OrdersStatistics>lambdaQuery()
                .orderByDesc(OrdersStatistics::getStatTime));
    }
}
