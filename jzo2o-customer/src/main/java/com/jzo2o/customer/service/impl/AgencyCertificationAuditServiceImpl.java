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
import com.jzo2o.customer.mapper.AgencyCertificationAuditMapper;
import com.jzo2o.customer.model.domain.AgencyCertificationAudit;
import com.jzo2o.customer.model.dto.AgencyCertificationUpdateDTO;
import com.jzo2o.customer.model.dto.request.AgencyCertificationAuditAddReqDTO;
import com.jzo2o.customer.model.dto.request.AgencyCertificationAuditPageQueryReqDTO;
import com.jzo2o.customer.model.dto.request.CertificationAuditReqDTO;
import com.jzo2o.customer.model.dto.response.AgencyCertificationAuditResDTO;
import com.jzo2o.customer.model.dto.response.RejectReasonResDTO;
import com.jzo2o.customer.service.IAgencyCertificationAuditService;
import com.jzo2o.customer.service.IAgencyCertificationService;
import com.jzo2o.mvc.utils.UserContext;
import com.jzo2o.mysql.utils.PageHelperUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * <p>
 * 机构认证信息审核表 服务实现类
 * </p>
 *
 * @author itcast
 */
@Service
public class AgencyCertificationAuditServiceImpl extends ServiceImpl<AgencyCertificationAuditMapper, AgencyCertificationAudit> implements IAgencyCertificationAuditService {

    @Resource
    private IAgencyCertificationService agencyCertificationService;

    /**
     * 提交认证申请
     *
     * @param agencyCertificationAuditAddReqDTO 机构认证申请请求体
     */
    @Override
    public void applyCertification(AgencyCertificationAuditAddReqDTO agencyCertificationAuditAddReqDTO) {
        Long serveProviderId = UserContext.currentUserId();

        //1. 保存审核记录
        AgencyCertificationAudit audit = BeanUtil.toBean(agencyCertificationAuditAddReqDTO, AgencyCertificationAudit.class);
        audit.setServeProviderId(serveProviderId);
        audit.setAuditStatus(0);//审核状态: 未审核
        audit.setCertificationStatus(CertificationStatusEnum.PROGRESSING.getStatus());//认证状态: 认证中
        this.save(audit);

        //2. 更新认证表信息, 认证状态为认证中
        AgencyCertificationUpdateDTO updateDTO = AgencyCertificationUpdateDTO.builder()
                .id(serveProviderId)
                .name(agencyCertificationAuditAddReqDTO.getName())
                .idNumber(agencyCertificationAuditAddReqDTO.getIdNumber())
                .legalPersonName(agencyCertificationAuditAddReqDTO.getLegalPersonName())
                .legalPersonIdCardNo(agencyCertificationAuditAddReqDTO.getLegalPersonIdCardNo())
                .businessLicense(agencyCertificationAuditAddReqDTO.getBusinessLicense())
                .certificationStatus(CertificationStatusEnum.PROGRESSING.getStatus())
                .build();
        agencyCertificationService.updateByServeProviderId(updateDTO);
    }

    /**
     * 查询最新的驳回原因
     *
     * @return 驳回原因
     */
    @Override
    public RejectReasonResDTO rejectReason() {
        Long serveProviderId = UserContext.currentUserId();

        //查询当前机构最新一条审核记录的驳回原因
        AgencyCertificationAudit audit = this.lambdaQuery()
                .eq(AgencyCertificationAudit::getServeProviderId, serveProviderId)
                .orderByDesc(AgencyCertificationAudit::getCreateTime)
                .last("limit 1")
                .one();
        return new RejectReasonResDTO(ObjectUtil.isNull(audit) ? null : audit.getRejectReason());
    }

    /**
     * 审核机构认证分页查询
     *
     * @param pageQueryDTO 分页查询请求
     * @return 分页结果
     */
    @Override
    public PageResult<AgencyCertificationAuditResDTO> page(AgencyCertificationAuditPageQueryReqDTO pageQueryDTO) {
        PageResult<AgencyCertificationAudit> pageResult = PageHelperUtils.selectPage(pageQueryDTO, () -> baseMapper.selectList(Wrappers.<AgencyCertificationAudit>lambdaQuery()
                .like(ObjectUtil.isNotEmpty(pageQueryDTO.getName()), AgencyCertificationAudit::getName, pageQueryDTO.getName())
                .like(ObjectUtil.isNotEmpty(pageQueryDTO.getLegalPersonName()), AgencyCertificationAudit::getLegalPersonName, pageQueryDTO.getLegalPersonName())
                .eq(ObjectUtil.isNotNull(pageQueryDTO.getAuditStatus()), AgencyCertificationAudit::getAuditStatus, pageQueryDTO.getAuditStatus())
                .eq(ObjectUtil.isNotNull(pageQueryDTO.getCertificationStatus()), AgencyCertificationAudit::getCertificationStatus, pageQueryDTO.getCertificationStatus())
                .orderByDesc(AgencyCertificationAudit::getCreateTime)));
        return PageResult.of(pageResult, AgencyCertificationAuditResDTO.class);
    }

    /**
     * 审核机构认证信息
     *
     * @param id                       审核记录id
     * @param certificationAuditReqDTO 认证信息审核请求体
     */
    @Override
    @Transactional
    public void audit(Long id, CertificationAuditReqDTO certificationAuditReqDTO) {
        CurrentUserInfo currentUser = UserContext.currentUser();

        //1. 更新审核记录: 已审核 + 审核人 + 审核时间 + 认证状态
        LambdaUpdateWrapper<AgencyCertificationAudit> updateWrapper = Wrappers.<AgencyCertificationAudit>lambdaUpdate()
                .eq(AgencyCertificationAudit::getId, id)
                .set(AgencyCertificationAudit::getAuditStatus, 1)//审核状态: 已审核
                .set(AgencyCertificationAudit::getAuditorId, currentUser.getId())
                .set(AgencyCertificationAudit::getAuditorName, currentUser.getName())
                .set(AgencyCertificationAudit::getAuditTime, LocalDateTime.now())
                .set(AgencyCertificationAudit::getCertificationStatus, certificationAuditReqDTO.getCertificationStatus())
                .set(ObjectUtil.equal(certificationAuditReqDTO.getCertificationStatus(), CertificationStatusEnum.FAIL.getStatus()),
                        AgencyCertificationAudit::getRejectReason, certificationAuditReqDTO.getRejectReason());
        boolean update = this.update(updateWrapper);
        if (!update) {
            throw new ForbiddenOperationException("审核失败");
        }

        //2. 同步更新认证表的认证状态
        AgencyCertificationUpdateDTO updateDTO = AgencyCertificationUpdateDTO.builder()
                .id(this.getById(id).getServeProviderId())
                .certificationStatus(certificationAuditReqDTO.getCertificationStatus())
                .certificationTime(LocalDateTime.now())
                .build();
        agencyCertificationService.updateByServeProviderId(updateDTO);
    }
}
