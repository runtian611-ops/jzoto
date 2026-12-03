package com.jzo2o.customer.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.jzo2o.common.expcetions.ForbiddenOperationException;
import com.jzo2o.common.model.CurrentUserInfo;
import com.jzo2o.common.model.PageResult;
import com.jzo2o.customer.enums.CertificationStatusEnum;
import com.jzo2o.customer.mapper.WorkerCertificationAuditMapper;
import com.jzo2o.customer.model.domain.WorkerCertificationAudit;
import com.jzo2o.customer.model.dto.WorkerCertificationUpdateDTO;
import com.jzo2o.customer.model.dto.request.CertificationAuditReqDTO;
import com.jzo2o.customer.model.dto.request.WorkerCertificationAuditAddReqDTO;
import com.jzo2o.customer.model.dto.request.WorkerCertificationAuditPageQueryReqDTO;
import com.jzo2o.customer.model.dto.response.RejectReasonResDTO;
import com.jzo2o.customer.model.dto.response.WorkerCertificationAuditResDTO;
import com.jzo2o.customer.service.IWorkerCertificationAuditService;
import com.jzo2o.customer.service.IWorkerCertificationService;
import com.jzo2o.mvc.utils.UserContext;
import com.jzo2o.mysql.utils.PageHelperUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * <p>
 * 服务人员认证信息审核表 服务实现类
 * </p>
 *
 * @author itcast
 */
@Service
public class WorkerCertificationAuditServiceImpl extends ServiceImpl<WorkerCertificationAuditMapper, WorkerCertificationAudit> implements IWorkerCertificationAuditService {

    @Resource
    private IWorkerCertificationService workerCertificationService;

    /**
     * 提交认证申请
     *
     * @param workerCertificationAuditAddReqDTO 服务人员认证申请请求体
     */
    @Override
    public void applyCertification(WorkerCertificationAuditAddReqDTO workerCertificationAuditAddReqDTO) {
        Long serveProviderId = UserContext.currentUserId();

        //1. 保存审核记录
        WorkerCertificationAudit audit = BeanUtil.toBean(workerCertificationAuditAddReqDTO, WorkerCertificationAudit.class);
        audit.setServeProviderId(serveProviderId);
        audit.setAuditStatus(0);//审核状态: 未审核
        audit.setCertificationStatus(CertificationStatusEnum.PROGRESSING.getStatus());//认证状态: 认证中
        this.save(audit);

        //2. 更新认证表信息, 认证状态为认证中
        WorkerCertificationUpdateDTO updateDTO = new WorkerCertificationUpdateDTO();
        updateDTO.setId(serveProviderId);
        updateDTO.setName(workerCertificationAuditAddReqDTO.getName());
        updateDTO.setIdCardNo(workerCertificationAuditAddReqDTO.getIdCardNo());
        updateDTO.setFrontImg(workerCertificationAuditAddReqDTO.getFrontImg());
        updateDTO.setBackImg(workerCertificationAuditAddReqDTO.getBackImg());
        updateDTO.setCertificationMaterial(workerCertificationAuditAddReqDTO.getCertificationMaterial());
        updateDTO.setCertificationStatus(CertificationStatusEnum.PROGRESSING.getStatus());
        workerCertificationService.updateById(updateDTO);
    }

    /**
     * 查询最新的驳回原因
     *
     * @return 驳回原因
     */
    @Override
    public RejectReasonResDTO rejectReason() {
        Long serveProviderId = UserContext.currentUserId();

        //查询当前用户最新一条审核记录的驳回原因
        WorkerCertificationAudit audit = this.lambdaQuery()
                .eq(WorkerCertificationAudit::getServeProviderId, serveProviderId)
                .orderByDesc(WorkerCertificationAudit::getCreateTime)
                .last("limit 1")
                .one();
        return new RejectReasonResDTO(ObjectUtil.isNull(audit) ? null : audit.getRejectReason());
    }

    /**
     * 审核服务人员认证分页查询
     *
     * @param pageQueryDTO 分页查询请求
     * @return 分页结果
     */
    @Override
    public PageResult<WorkerCertificationAuditResDTO> page(WorkerCertificationAuditPageQueryReqDTO pageQueryDTO) {
        PageResult<WorkerCertificationAudit> pageResult = PageHelperUtils.selectPage(pageQueryDTO, () -> baseMapper.selectList(Wrappers.<WorkerCertificationAudit>lambdaQuery()
                .like(ObjectUtil.isNotEmpty(pageQueryDTO.getName()), WorkerCertificationAudit::getName, pageQueryDTO.getName())
                .like(ObjectUtil.isNotEmpty(pageQueryDTO.getIdCardNo()), WorkerCertificationAudit::getIdCardNo, pageQueryDTO.getIdCardNo())
                .eq(ObjectUtil.isNotNull(pageQueryDTO.getAuditStatus()), WorkerCertificationAudit::getAuditStatus, pageQueryDTO.getAuditStatus())
                .eq(ObjectUtil.isNotNull(pageQueryDTO.getCertificationStatus()), WorkerCertificationAudit::getCertificationStatus, pageQueryDTO.getCertificationStatus())
                .orderByDesc(WorkerCertificationAudit::getCreateTime)));
        return PageResult.of(pageResult, WorkerCertificationAuditResDTO.class);
    }

    /**
     * 审核服务人员认证信息
     *
     * @param id                       审核记录id
     * @param certificationAuditReqDTO 认证信息审核请求体
     */
    @Override
    @Transactional
    public void audit(Long id, CertificationAuditReqDTO certificationAuditReqDTO) {
        CurrentUserInfo currentUser = UserContext.currentUser();

        //1. 更新审核记录: 已审核 + 审核人 + 审核时间 + 认证状态
        LambdaUpdateWrapper<WorkerCertificationAudit> updateWrapper = Wrappers.<WorkerCertificationAudit>lambdaUpdate()
                .eq(WorkerCertificationAudit::getId, id)
                .set(WorkerCertificationAudit::getAuditStatus, 1)//审核状态: 已审核
                .set(WorkerCertificationAudit::getAuditorId, currentUser.getId())
                .set(WorkerCertificationAudit::getAuditorName, currentUser.getName())
                .set(WorkerCertificationAudit::getAuditTime, LocalDateTime.now())
                .set(WorkerCertificationAudit::getCertificationStatus, certificationAuditReqDTO.getCertificationStatus())
                .set(ObjectUtil.equal(certificationAuditReqDTO.getCertificationStatus(), CertificationStatusEnum.FAIL.getStatus()),
                        WorkerCertificationAudit::getRejectReason, certificationAuditReqDTO.getRejectReason());
        boolean update = this.update(updateWrapper);
        if (!update) {
            throw new ForbiddenOperationException("审核失败");
        }

        //2. 同步更新认证表的认证状态
        WorkerCertificationUpdateDTO updateDTO = new WorkerCertificationUpdateDTO();
        updateDTO.setId(this.getById(id).getServeProviderId());
        updateDTO.setCertificationStatus(certificationAuditReqDTO.getCertificationStatus());
        updateDTO.setCertificationTime(LocalDateTime.now());
        workerCertificationService.updateById(updateDTO);
    }
}
