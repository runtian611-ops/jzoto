package com.jzo2o.orders.history.model.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * <p>
 * 订单每日统计（jzo2o-orders-history库）
 * </p>
 *
 * @author itcast
 */
@Data
@EqualsAndHashCode(callSuper = false)
@Accessors(chain = true)
@TableName("orders_statistics")
public class OrdersStatistics implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * id
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 统计日期，格式：yyyyMMdd
     */
    private Integer statTime;

    /**
     * 有效订单数
     */
    private Integer effectiveOrderNum;

    /**
     * 取消订单数
     */
    private Integer cancelOrderNum;

    /**
     * 关闭订单数
     */
    private Integer closeOrderNum;

    /**
     * 订单总数
     */
    private Integer ordersTotalNum;

    /**
     * 有效订单总额
     */
    private BigDecimal effectiveOrderTotalAmount;

    /**
     * 单均价
     */
    private BigDecimal avgPrice;
}
