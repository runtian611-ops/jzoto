package com.jzo2o.orders.history.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.jzo2o.orders.history.model.domain.OrdersStatistics;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 订单每日统计 Mapper
 */
public interface OrdersStatisticsMapper extends BaseMapper<OrdersStatistics> {

    /**
     * 按天统计订单，输出下单日期、有效订单数、取消订单数、关闭订单数、有效订单总金额
     *
     * @param day 统计该日期之后的数据，格式：yyyyMMdd
     * @return 统计结果
     */
    List<OrdersStatistics> selectDayStatistics(@Param("day") int day);
}
