package com.jzo2o.orders.seize.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.jzo2o.orders.base.model.domain.OrdersSeize;
import com.jzo2o.orders.seize.model.dto.response.OrdersSeizeListResDTO;

import java.util.List;

/**
 * 抢单服务类
 */
public interface IOrdersSeizeService extends IService<OrdersSeize> {

    /**
     * 滚动查询抢单列表
     *
     * @param serveTypeId  服务类型id，可以为空
     * @param serveItemIds 服务项id列表，可以为空
     * @param sortBy       排序字段，滚动分页时为上一页最后一条的排序值
     * @return 抢单列表
     */
    List<OrdersSeizeListResDTO.OrdersSeize> queryForList(Long serveTypeId, List<Long> serveItemIds, Long sortBy);

    /**
     * 抢单
     *
     * @param serveProviderId   服务人员或机构id
     * @param serveProviderType 服务人员或机构类型，2：服务人员，3：机构
     * @param id                抢单id
     */
    void seize(Long serveProviderId, Integer serveProviderType, Long id);

    /**
     * 抢单结果同步处理，生成服务单、更新订单状态、删除抢单池数据
     *
     * @param id                订单id
     * @param serveProviderId   服务人员或机构id
     * @param serveProviderType 服务人员或机构类型，2：服务人员，3：机构
     * @param isMachineSeize    是否机器抢单
     */
    void seizeCommit(Long id, Long serveProviderId, Integer serveProviderType, Boolean isMachineSeize);
}
