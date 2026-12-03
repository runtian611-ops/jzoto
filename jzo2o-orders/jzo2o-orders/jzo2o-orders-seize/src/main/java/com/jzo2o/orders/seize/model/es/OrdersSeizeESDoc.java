package com.jzo2o.orders.seize.model.es;

import com.jzo2o.common.model.Location;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 抢单池ES文档，对应索引orders_seize
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrdersSeizeESDoc {

    /**
     * 订单id
     */
    private Long id;

    /**
     * 城市编码
     */
    private String cityCode;

    /**
     * 服务分类id
     */
    private Long serveTypeId;

    /**
     * 服务分类名称
     */
    private String serveTypeName;

    /**
     * 服务项id
     */
    private Long serveItemId;

    /**
     * 服务项名称
     */
    private String serveItemName;

    /**
     * 服务项图片
     */
    private String serveItemImg;

    /**
     * 服务地址
     */
    private String serveAddress;

    /**
     * 订单金额
     */
    private BigDecimal ordersAmount;

    /**
     * 服务开始时间
     */
    private String serveStartTime;

    /**
     * 服务时间，用于判断抢单时间冲突，格式yyyyMMddHH
     */
    private Integer serveTime;

    /**
     * 经纬度
     */
    private Location location;

    /**
     * 服务数量
     */
    private Integer purNum;

    /**
     * 排序字段
     */
    private Long sortBy;

    /**
     * 关键字（服务名称+服务地址）
     */
    private String keyWords;
}
