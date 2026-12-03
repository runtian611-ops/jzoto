package com.jzo2o.orders.history.model.dto.response;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.write.style.ColumnWidth;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 订单统计报表导出数据
 */
@Data
@ApiModel("订单统计报表导出数据")
public class OrdersStatisticsExcelDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ColumnWidth(15)
    @ExcelProperty("下单日期")
    @ApiModelProperty("下单日期，格式：yyyyMMdd")
    private Integer statTime;

    @ColumnWidth(15)
    @ExcelProperty("有效订单数")
    @ApiModelProperty("有效订单数")
    private Integer effectiveOrderNum;

    @ColumnWidth(15)
    @ExcelProperty("取消订单数")
    @ApiModelProperty("取消订单数")
    private Integer cancelOrderNum;

    @ColumnWidth(15)
    @ExcelProperty("关闭订单数")
    @ApiModelProperty("关闭订单数")
    private Integer closeOrderNum;

    @ColumnWidth(15)
    @ExcelProperty("订单总数")
    @ApiModelProperty("订单总数")
    private Integer ordersTotalNum;

    @ColumnWidth(20)
    @ExcelProperty("有效订单总额")
    @ApiModelProperty("有效订单总额")
    private BigDecimal effectiveOrderTotalAmount;

    @ColumnWidth(15)
    @ExcelProperty("单均价")
    @ApiModelProperty("单均价")
    private BigDecimal avgPrice;
}
