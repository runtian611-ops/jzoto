package com.jzo2o.orders.history.controller.operation;

import com.jzo2o.common.model.PageResult;
import com.jzo2o.orders.history.model.dto.request.HistoryOrdersPageQueryReqDTO;
import com.jzo2o.orders.history.model.dto.response.HistoryOrdersResDTO;
import com.jzo2o.orders.history.service.IHistoryOrdersService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * 运营端-历史订单相关接口，查询jzo2o-orders-history库history_orders表（冷数据）
 */
@RestController("operationHistoryOrdersController")
@Api(tags = "运营端-历史订单相关接口")
@RequestMapping("/operation/history-orders")
public class HistoryOrdersController {

    @Resource
    private IHistoryOrdersService historyOrdersService;

    /**
     * 运营端分页查询历史订单
     *
     * @param pageQueryReqDTO 分页查询参数
     * @return 历史订单分页结果
     */
    @PostMapping("/queryForPage")
    @ApiOperation("运营端历史订单分页查询")
    public PageResult<HistoryOrdersResDTO> queryForPage(@RequestBody HistoryOrdersPageQueryReqDTO pageQueryReqDTO) {
        return historyOrdersService.queryForPage(pageQueryReqDTO);
    }
}
