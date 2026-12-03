package com.jzo2o.orders.history.model.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 历史订单响应数据
 */
@Data
@ApiModel("历史订单响应数据")
public class HistoryOrdersResDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty("订单id")
    private Long id;

    @ApiModelProperty("下单用户id")
    private Long userId;

    @ApiModelProperty("服务类型id")
    private Long serveTypeId;

    @ApiModelProperty("服务项id")
    private Long serveItemId;

    @ApiModelProperty("服务类型名称")
    private String serveTypeName;

    @ApiModelProperty("服务项名称")
    private String serveItemName;

    @ApiModelProperty("服务项图片")
    private String serveItemImg;

    @ApiModelProperty("订单状态")
    private Integer ordersStatus;

    @ApiModelProperty("支付状态")
    private Integer payStatus;

    @ApiModelProperty("订单总金额")
    private BigDecimal totalAmount;

    @ApiModelProperty("实付金额")
    private BigDecimal realPayAmount;

    @ApiModelProperty("服务地址")
    private String serveAddress;

    @ApiModelProperty("联系人手机号")
    private String contactsPhone;

    @ApiModelProperty("联系人姓名")
    private String contactsName;

    @ApiModelProperty("下单时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    private LocalDateTime placeOrderTime;

    @ApiModelProperty("服务开始时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    private LocalDateTime serveStartTime;

    @ApiModelProperty("订单完成时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    private LocalDateTime tradeFinishTime;

    @ApiModelProperty("取消/退单时间")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @JsonSerialize(using = LocalDateTimeSerializer.class)
    private LocalDateTime cancelTime;

    @ApiModelProperty("取消/退单原因")
    private String cancelReason;

    @ApiModelProperty("城市编码")
    private String cityCode;

    @ApiModelProperty("服务人员或机构id")
    private Long serveProviderId;

    @ApiModelProperty("服务人员或机构类型")
    private Integer serveProviderType;
}
