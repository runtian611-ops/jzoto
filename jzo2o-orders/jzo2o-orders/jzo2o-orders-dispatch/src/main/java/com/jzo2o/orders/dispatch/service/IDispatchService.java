package com.jzo2o.orders.dispatch.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.jzo2o.orders.base.model.domain.OrdersDispatch;

import java.util.List;

/**
 * 派单服务类
 */
public interface IDispatchService extends IService<OrdersDispatch> {

    /**
     * 查询派单池中到期待派的订单
     *
     * @return 到期的派单池订单列表
     */
    List<OrdersDispatch> queryDispatchList();

    /**
     * 派单，为订单挑选合适的服务者，派单成功写入派单结果同步队列，失败则转人工或延期重试
     *
     * @param ordersDispatch 派单池订单
     */
    void dispatch(OrdersDispatch ordersDispatch);

    /**
     * 派单结果同步处理，生成服务单、更新订单状态、删除派单池数据
     *
     * @param id                订单id
     * @param serveProviderId   服务人员或机构id
     * @param serveProviderType 服务人员或机构类型，2：服务人员，3：机构
     */
    void dispatchCommit(Long id, Long serveProviderId, Integer serveProviderType);
}
