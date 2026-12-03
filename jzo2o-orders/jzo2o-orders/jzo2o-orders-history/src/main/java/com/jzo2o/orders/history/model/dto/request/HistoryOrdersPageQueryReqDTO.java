package com.jzo2o.orders.history.model.dto.request;

import com.jzo2o.common.model.dto.PageQueryDTO;
import io.swagger.annotations.ApiModel;
import io.swagger.annotations.ApiModelProperty;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serializable;

/**
 * 历史订单分页查询参数
 */
@Data
@EqualsAndHashCode(callSuper = true)
@ApiModel("历史订单分页查询参数")
public class HistoryOrdersPageQueryReqDTO extends PageQueryDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    @ApiModelProperty(value = "订单id")
    private Long id;

    @ApiModelProperty(value = "订单所属人id")
    private Long userId;

    @ApiModelProperty(value = "联系人手机号")
    private String contactsPhone;

    @ApiModelProperty(value = "服务项名称")
    private String serveItemName;

    @ApiModelProperty(value = "服务人员或机构id")
    private Long serveProviderId;

    @ApiModelProperty(value = "订单状态")
    private Integer ordersStatus;

    @ApiModelProperty(value = "下单开始时间，格式：yyyyMMdd")
    private Integer minPlaceOrderDay;

    @ApiModelProperty(value = "下单结束时间，格式：yyyyMMdd")
    private Integer maxPlaceOrderDay;
}
