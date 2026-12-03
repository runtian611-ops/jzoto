package com.jzo2o.customer.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.jzo2o.customer.model.domain.BankAccount;
import com.jzo2o.customer.model.dto.request.BankAccountUpsertReqDTO;
import com.jzo2o.customer.model.dto.response.BankAccountResDTO;

/**
 * 银行账户 服务类
 *
 * @author itcast
 */
public interface IBankAccountService extends IService<BankAccount> {

    /**
     * 新增或更新银行账号信息
     *
     * @param bankAccountUpsertReqDTO 银行账户新增或更新请求体
     */
    void upsert(BankAccountUpsertReqDTO bankAccountUpsertReqDTO);

    /**
     * 获取当前用户银行账号
     *
     * @return 银行账户响应体
     */
    BankAccountResDTO getCurrentUserBankAccount();
}
