package com.jzo2o.orders.dispatch.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 服务人员/机构信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServeProviderDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 服务人员或机构id
     */
    private Long id;

    /**
     * 服务人员或机构类型，2：服务人员，3：机构
     */
    private Integer serveProviderType;

    /**
     * 城市编码
     */
    private String cityCode;

    /**
     * 接单距离，单位km（派单时ES按距离排序获取）
     */
    private Double acceptanceDistance;

    /**
     * 已接单数
     */
    private Integer acceptanceNum;

    /**
     * 已接单服务时间列表
     */
    private List<Integer> serveTimes;
}
