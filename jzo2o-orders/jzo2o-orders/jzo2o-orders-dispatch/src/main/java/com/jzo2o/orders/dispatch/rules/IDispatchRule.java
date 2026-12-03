package com.jzo2o.orders.dispatch.rules;

import com.jzo2o.orders.dispatch.model.dto.ServeProviderDTO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 派单过滤规则接口，从ES查询出的候选服务者中过滤掉不符合条件的服务者
 */
public interface IDispatchRule {

    /**
     * 过滤服务人员/机构
     *
     * @param serveProviderDTOS 候选服务人员/机构列表
     * @param serveItemNum      购买数量
     * @param serveStartTime    预约时间
     * @return 过滤后的服务人员/机构列表
     */
    List<ServeProviderDTO> filter(List<ServeProviderDTO> serveProviderDTOS, Integer serveItemNum, LocalDateTime serveStartTime);
}
