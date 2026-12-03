package com.jzo2o.orders.history.controller.operation;

import com.alibaba.excel.EasyExcel;
import cn.hutool.core.bean.BeanUtil;
import com.jzo2o.orders.history.model.domain.OrdersStatistics;
import com.jzo2o.orders.history.model.dto.response.OrdersStatisticsExcelDTO;
import com.jzo2o.orders.history.service.IOrdersStatisticsService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.List;

/**
 * 运营端-订单统计相关接口
 */
@Slf4j
@RestController("operationOrdersStatisticsController")
@Api(tags = "运营端-订单统计相关接口")
@RequestMapping("/operation/orders-statistics")
public class OrdersStatisticsController {

    @Resource
    private IOrdersStatisticsService ordersStatisticsService;

    /**
     * 运营端首页查询统计数据
     *
     * @return 统计数据列表
     */
    @GetMapping("/homePage")
    @ApiOperation("运营端首页查询统计数据")
    public List<OrdersStatistics> homePage() {
        return ordersStatisticsService.homePage();
    }

    /**
     * 下载统计报表
     *
     * @param response 响应
     */
    @GetMapping("/downloadStatistics")
    @ApiOperation("下载统计报表")
    public void downloadStatistics(HttpServletResponse response) throws IOException {
        //1.查询统计报表数据
        List<OrdersStatistics> statisticsList = ordersStatisticsService.queryList();
        List<OrdersStatisticsExcelDTO> excelData = BeanUtil.copyToList(statisticsList, OrdersStatisticsExcelDTO.class);
        //2.easyexcel导出报表
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("订单统计报表", "UTF-8").replaceAll("\\+", "%20");
        response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");
        EasyExcel.write(response.getOutputStream(), OrdersStatisticsExcelDTO.class)
                .sheet("订单统计")
                .doWrite(excelData);
    }
}
