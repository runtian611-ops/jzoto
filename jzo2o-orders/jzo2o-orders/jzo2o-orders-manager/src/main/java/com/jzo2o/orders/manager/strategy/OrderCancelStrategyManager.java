package com.jzo2o.orders.manager.strategy;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.jzo2o.api.market.CouponApi;
import com.jzo2o.api.market.dto.request.CouponUseBackReqDTO;
import com.jzo2o.common.expcetions.ForbiddenOperationException;
import com.jzo2o.orders.base.enums.OrderStatusEnum;
import com.jzo2o.orders.base.mapper.OrdersMapper;
import com.jzo2o.orders.base.model.domain.Orders;
import com.jzo2o.orders.manager.model.dto.OrderCancelDTO;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 订单取消策略管理器(上下文环境类)
 */
@Component
@Slf4j
public class OrderCancelStrategyManager {

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private CouponApi couponApi;

    /**
     * key格式：userType+":"+orderStatusEnum，例：1:NO_PAY
     * Spring 会自动将所有 OrderCancelStrategy 类型的 bean 注入到此 map 中, key 为 bean 名称
     */
    @Autowired
    private Map<String, OrderCancelStrategy> strategyMap;

    /**
     * 订单取消
     *
     * @param orderCancelDTO 取消订单的参数
     */
    @GlobalTransactional(rollbackFor = Exception.class)
    public void cancel(OrderCancelDTO orderCancelDTO) {
        //1. 根据订单id查询订单信息,如果订单不存在, 直接返回错误
        Orders orders = ordersMapper.selectById(orderCancelDTO.getId());
        if (ObjectUtil.isNull(orders)) {
            throw new ForbiddenOperationException("订单不存在");
        }
        BeanUtil.copyProperties(orders, orderCancelDTO);

        //添加退回优惠券的逻辑
        if (orders.getDiscountAmount().compareTo(BigDecimal.ZERO) > 0) {
            CouponUseBackReqDTO couponUseBackReqDTO = new CouponUseBackReqDTO();
            couponUseBackReqDTO.setOrdersId(orders.getId());//订单id
            couponUseBackReqDTO.setUserId(orders.getUserId());//用户id
            couponApi.useBack(couponUseBackReqDTO);
        }

        //2. 根据用户类型和订单状态获取策略对象
        OrderStatusEnum orderStatusEnum = OrderStatusEnum.codeOf(orders.getOrdersStatus());
        if (ObjectUtil.isNull(orderStatusEnum)) {
            throw new ForbiddenOperationException("不被许可的操作");
        }
        String key = orderCancelDTO.getCurrentUserType() + ":" + orderStatusEnum;
        OrderCancelStrategy strategy = strategyMap.get(key);
        if (ObjectUtil.isEmpty(strategy)) {
            throw new ForbiddenOperationException("不被许可的操作");
        }

        //3. 执行策略对象的方法
        strategy.cancel(orderCancelDTO);
    }
}
