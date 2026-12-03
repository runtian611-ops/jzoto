package com.jzo2o.customer.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.jzo2o.common.model.PageResult;
import com.jzo2o.customer.model.domain.WorkerCertificationAudit;
import com.jzo2o.customer.model.dto.request.CertificationAuditReqDTO;
import com.jzo2o.customer.model.dto.request.WorkerCertificationAuditAddReqDTO;
import com.jzo2o.customer.model.dto.request.WorkerCertificationAuditPageQueryReqDTO;
import com.jzo2o.customer.model.dto.response.RejectReasonResDTO;
import com.jzo2o.customer.model.dto.response.WorkerCertificationAuditResDTO;

/**
 * 服务人员认证信息审核表 服务类
 *
 * @author itcast
 */
public interface IWorkerCertificationAuditService extends IService<WorkerCertificationAudit> {

    /**
     * 提交认证申请
     *
     * @param workerCertificationAuditAddReqDTO 服务人员认证申请请求体
     */
    void applyCertification(WorkerCertificationAuditAddReqDTO workerCertificationAuditAddReqDTO);

    /**
     * 查询最新的驳回原因
     *
     * @return 驳回原因
     */
    RejectReasonResDTO rejectReason();

    /**
     * 审核服务人员认证分页查询
     *
     * @param pageQueryDTO 分页查询请求
     * @return 分页结果
     */
    PageResult<WorkerCertificationAuditResDTO> page(WorkerCertificationAuditPageQueryReqDTO pageQueryDTO);

    /**
     * 审核服务人员认证信息
     *
     * @param id                      审核记录id
     * @param certificationAuditReqDTO 认证信息审核请求体
     */
    void audit(Long id, CertificationAuditReqDTO certificationAuditReqDTO);
}
