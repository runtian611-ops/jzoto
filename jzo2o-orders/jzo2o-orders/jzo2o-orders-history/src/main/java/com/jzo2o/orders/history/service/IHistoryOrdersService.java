package com.jzo2o.orders.history.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.jzo2o.common.model.PageResult;
import com.jzo2o.orders.base.model.domain.HistoryOrdersServeSync;
import com.jzo2o.orders.base.model.domain.HistoryOrdersSync;
import com.jzo2o.orders.history.model.domain.HistoryOrders;
import com.jzo2o.orders.history.model.dto.request.HistoryOrdersPageQueryReqDTO;
import com.jzo2o.orders.history.model.dto.response.HistoryOrdersResDTO;

import java.util.List;

/**
 * 历史订单服务类
 */
public interface IHistoryOrdersService extends IService<HistoryOrders> {

    /**
     * 运营端分页查询历史订单
     *
     * @param pageQueryReqDTO 分页查询参数
     * @return 历史订单分页结果
     */
    PageResult<HistoryOrdersResDTO> queryForPage(HistoryOrdersPageQueryReqDTO pageQueryReqDTO);

    /**
     * 批量保存历史订单同步数据
     *
     * @param data 历史订单同步数据
     */
    void saveHistoryOrdersSync(List<HistoryOrdersSync> data);

    /**
     * 批量删除历史订单同步数据
     *
     * @param ids 订单id列表
     */
    void deleteHistoryOrdersSync(List<Long> ids);

    /**
     * 批量保存历史服务单同步数据
     *
     * @param data 历史服务单同步数据
     */
    void saveHistoryOrdersServeSync(List<HistoryOrdersServeSync> data);

    /**
     * 批量删除历史服务单同步数据
     *
     * @param ids 订单id列表
     */
    void deleteHistoryOrdersServeSync(List<Long> ids);

    /**
     * 每日历史订单迁移任务，将同步表（history_orders_sync/history_orders_serve_sync）中
     * sort_time小于等于昨天的数据迁移到历史订单表（history_orders/history_orders_serve）
     */
    void migrateHistoryOrders();
}
