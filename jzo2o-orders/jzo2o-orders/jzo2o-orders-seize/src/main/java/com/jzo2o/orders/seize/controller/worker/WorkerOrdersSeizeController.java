package com.jzo2o.orders.seize.controller.worker;

import com.jzo2o.mvc.utils.UserContext;
import com.jzo2o.orders.seize.model.dto.response.OrdersSeizeListResDTO;
import com.jzo2o.orders.seize.service.IOrdersSeizeService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.util.List;

/**
 * 服务端-抢单相关接口
 */
@RestController("workerOrdersSeizeController")
@Api(tags = "服务端-抢单相关接口")
@RequestMapping("/worker/orders-seize")
public class WorkerOrdersSeizeController {

    @Resource
    private IOrdersSeizeService ordersSeizeService;

    /**
     * 滚动查询抢单列表
     *
     * @param serveTypeId  服务类型id，可以为空
     * @param serveItemIds 服务项id列表，可以为空
     * @param sortBy       排序字段，滚动分页时为上一页最后一条的排序值
     * @return 抢单列表
     */
    @GetMapping("/queryForList")
    @ApiOperation("滚动查询抢单列表")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "serveTypeId", value = "服务类型id"),
            @ApiImplicitParam(name = "serveItemIds", value = "服务项id列表"),
            @ApiImplicitParam(name = "sortBy", value = "排序字段（滚动分页）")
    })
    public List<OrdersSeizeListResDTO.OrdersSeize> queryForList(
            @RequestParam(value = "serveTypeId", required = false) Long serveTypeId,
            @RequestParam(value = "serveItemIds", required = false) List<Long> serveItemIds,
            @RequestParam(value = "sortBy", required = false) Long sortBy) {
        return ordersSeizeService.queryForList(serveTypeId, serveItemIds, sortBy);
    }

    /**
     * 抢单
     *
     * @param id 抢单id
     */
    @PutMapping("/seize/{id}")
    @ApiOperation("抢单")
    public void seize(@PathVariable("id") Long id) {
        ordersSeizeService.seize(UserContext.currentUserId(), UserContext.currentUser().getUserType(), id);
    }
}
