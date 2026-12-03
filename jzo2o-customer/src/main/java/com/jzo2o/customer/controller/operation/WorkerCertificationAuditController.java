package com.jzo2o.customer.controller.operation;

import com.jzo2o.common.model.PageResult;
import com.jzo2o.customer.model.dto.request.CertificationAuditReqDTO;
import com.jzo2o.customer.model.dto.request.WorkerCertificationAuditPageQueryReqDTO;
import com.jzo2o.customer.model.dto.response.WorkerCertificationAuditResDTO;
import com.jzo2o.customer.service.IWorkerCertificationAuditService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;
import javax.validation.constraints.NotNull;

/**
 * @author itcast
 */
@Validated
@RestController("operationWorkerCertificationAuditController")
@RequestMapping("/operation/worker-certification-audit")
@Api(tags = "运营端 - 服务人员认证审核相关接口")
public class WorkerCertificationAuditController {

    @Resource
    private IWorkerCertificationAuditService workerCertificationAuditService;

    @GetMapping("/page")
    @ApiOperation("审核服务人员认证分页查询")
    public PageResult<WorkerCertificationAuditResDTO> page(WorkerCertificationAuditPageQueryReqDTO pageQueryDTO) {
        return workerCertificationAuditService.page(pageQueryDTO);
    }

    @PutMapping("/audit/{id}")
    @ApiOperation("审核服务人员认证信息")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "id", value = "审核记录id", required = true, dataTypeClass = Long.class),
            @ApiImplicitParam(name = "certificationStatus", value = "认证状态，2：认证成功，3：认证失败", required = true, dataTypeClass = Integer.class),
            @ApiImplicitParam(name = "rejectReason", value = "驳回原因", required = false, dataTypeClass = String.class)
    })
    public void audit(@NotNull(message = "id不能为空") @PathVariable("id") Long id,
                      @NotNull(message = "certificationStatus不能为空") @RequestParam("certificationStatus") Integer certificationStatus,
                      @RequestParam(value = "rejectReason", required = false) String rejectReason) {
        CertificationAuditReqDTO certificationAuditReqDTO = new CertificationAuditReqDTO();
        certificationAuditReqDTO.setCertificationStatus(certificationStatus);
        certificationAuditReqDTO.setRejectReason(rejectReason);
        workerCertificationAuditService.audit(id, certificationAuditReqDTO);
    }
}
