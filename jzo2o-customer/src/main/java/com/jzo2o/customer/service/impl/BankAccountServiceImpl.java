package com.jzo2o.customer.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.jzo2o.customer.mapper.BankAccountMapper;
import com.jzo2o.customer.model.domain.BankAccount;
import com.jzo2o.customer.model.dto.request.BankAccountUpsertReqDTO;
import com.jzo2o.customer.model.dto.response.BankAccountResDTO;
import com.jzo2o.customer.service.IBankAccountService;
import com.jzo2o.mvc.utils.UserContext;
import org.springframework.stereotype.Service;

/**
 * <p>
 * 银行账户 服务实现类
 * </p>
 *
 * @author itcast
 */
@Service
public class BankAccountServiceImpl extends ServiceImpl<BankAccountMapper, BankAccount> implements IBankAccountService {

    /**
     * 新增或更新银行账号信息
     *
     * @param bankAccountUpsertReqDTO 银行账户新增或更新请求体
     */
    @Override
    public void upsert(BankAccountUpsertReqDTO bankAccountUpsertReqDTO) {
        //1. 以当前登录用户id作为银行账户id
        bankAccountUpsertReqDTO.setId(UserContext.currentUserId());
        //2. 用户类型, 2：服务人员, 3：服务机构
        bankAccountUpsertReqDTO.setType(UserContext.currentUser().getUserType());

        //3. 保存, 存在则更新, 不存在则新增
        BankAccount bankAccount = BeanUtil.toBean(bankAccountUpsertReqDTO, BankAccount.class);
        this.saveOrUpdate(bankAccount, Wrappers.<BankAccount>lambdaUpdate().eq(BankAccount::getId, bankAccount.getId()));
    }

    /**
     * 获取当前用户银行账号
     *
     * @return 银行账户响应体
     */
    @Override
    public BankAccountResDTO getCurrentUserBankAccount() {
        BankAccount bankAccount = this.getById(UserContext.currentUserId());
        return BeanUtil.toBean(bankAccount, BankAccountResDTO.class);
    }
}
