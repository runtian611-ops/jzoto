package com.jzo2o.customer.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.jzo2o.common.model.PageResult;
import com.jzo2o.customer.model.domain.AgencyCertificationAudit;
import com.jzo2o.customer.model.dto.request.AgencyCertificationAuditAddReqDTO;
import com.jzo2o.customer.model.dto.request.AgencyCertificationAuditPageQueryReqDTO;
import com.jzo2o.customer.model.dto.request.CertificationAuditReqDTO;
import com.jzo2o.customer.model.dto.response.AgencyCertificationAuditResDTO;
import com.jzo2o.customer.model.dto.response.RejectReasonResDTO;

/**
 * 机构认证信息审核表 服务类
 *
 * @author itcast
 */
public interface IAgencyCertificationAuditService extends IService<AgencyCertificationAudit> {

    /**
     * 提交认证申请
     *
     * @param agencyCertificationAuditAddReqDTO 机构认证申请请求体
     */
    void applyCertification(AgencyCertificationAuditAddReqDTO agencyCertificationAuditAddReqDTO);

    /**
     * 查询最新的驳回原因
     *
     * @return 驳回原因
     */
    RejectReasonResDTO rejectReason();

    /**
     * 审核机构认证分页查询
     *
     * @param pageQueryDTO 分页查询请求
     * @return 分页结果
     */
    PageResult<AgencyCertificationAuditResDTO> page(AgencyCertificationAuditPageQueryReqDTO pageQueryDTO);

    /**
     * 审核机构认证信息
     *
     * @param id                       审核记录id
     * @param certificationAuditReqDTO 认证信息审核请求体
     */
    void audit(Long id, CertificationAuditReqDTO certificationAuditReqDTO);
}
