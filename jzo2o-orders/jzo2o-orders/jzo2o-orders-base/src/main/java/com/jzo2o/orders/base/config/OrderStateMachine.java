package com.jzo2o.orders.base.config;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.jzo2o.common.utils.DateUtils;
import com.jzo2o.orders.base.enums.OrderStatusEnum;
import com.jzo2o.orders.base.mapper.HistoryOrdersServeSyncMapper;
import com.jzo2o.orders.base.mapper.HistoryOrdersSyncMapper;
import com.jzo2o.orders.base.mapper.OrdersMapper;
import com.jzo2o.orders.base.mapper.OrdersServeMapper;
import com.jzo2o.orders.base.model.domain.HistoryOrdersServeSync;
import com.jzo2o.orders.base.model.domain.HistoryOrdersSync;
import com.jzo2o.orders.base.model.domain.Orders;
import com.jzo2o.orders.base.model.domain.OrdersServe;
import com.jzo2o.orders.base.model.dto.OrderSnapshotDTO;
import com.jzo2o.statemachine.AbstractStateMachine;
import com.jzo2o.statemachine.persist.StateMachinePersister;
import com.jzo2o.statemachine.snapshot.BizSnapshotService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;

/**
 * 订单状态机
 */
@Component
public class OrderStateMachine extends AbstractStateMachine<OrderSnapshotDTO> {

    @Resource
    private OrdersMapper ordersMapper;
    @Resource
    private OrdersServeMapper ordersServeMapper;
    @Resource
    private HistoryOrdersSyncMapper historyOrdersSyncMapper;
    @Resource
    private HistoryOrdersServeSyncMapper historyOrdersServeSyncMapper;

    public OrderStateMachine(StateMachinePersister stateMachinePersister, BizSnapshotService bizSnapshotService, RedisTemplate redisTemplate) {
        super(stateMachinePersister, bizSnapshotService, redisTemplate);
    }

    /**
     * 设置状态机名称
     *
     * @return 状态机名称
     */
    @Override
    protected String getName() {
        return "order";
    }

    /**
     * 设置状态机初始状态
     *
     * @return 状态机初始状态
     */
    @Override
    protected OrderStatusEnum getInitState() {
        return OrderStatusEnum.NO_PAY;
    }


    /**
     * 后置处理器，订单完成(500)、取消(600)、关闭(700)时向历史订单同步表写入记录，
     * 通过canal同步到历史订单库jzo2o-orders-history，用于冷热分离
     *
     * @param orderSnapshotDTO 订单快照
     */
    @Override
    protected void postProcessor(OrderSnapshotDTO orderSnapshotDTO) {
        Integer ordersStatus = orderSnapshotDTO.getOrdersStatus();
        boolean finished = ordersStatus.equals(OrderStatusEnum.FINISHED.getStatus());
        boolean canceled = ordersStatus.equals(OrderStatusEnum.CANCELED.getStatus());
        boolean closed = ordersStatus.equals(OrderStatusEnum.CLOSED.getStatus());
        if (!(finished || canceled || closed)) {
            return;
        }
        //1.查询订单信息
        Orders orders = ordersMapper.selectById(orderSnapshotDTO.getId());
        if (ObjectUtil.isNull(orders)) {
            return;
        }
        LocalDateTime now = DateUtils.now();
        //2.写入历史订单同步表history_orders_sync
        HistoryOrdersSync historyOrdersSync = BeanUtil.toBean(orders, HistoryOrdersSync.class);
        historyOrdersSync.setPlaceOrderTime(orders.getCreateTime());//下单时间
        historyOrdersSync.setTradeFinishTime(now);//订单完成时间
        //排序时间：订单完成/取消/关闭15天后迁移到历史订单表
        historyOrdersSync.setSortTime(now.plusDays(15));
        //下单时间统计字段
        LocalDateTime placeOrderTime = orders.getCreateTime() == null ? now : orders.getCreateTime();
        historyOrdersSync.setYear(Integer.parseInt(DateUtils.format(placeOrderTime, "yyyy")));
        historyOrdersSync.setMonth(Integer.parseInt(DateUtils.format(placeOrderTime, "yyyyMM")));
        historyOrdersSync.setDay(Integer.parseInt(DateUtils.format(placeOrderTime, "yyyyMMdd")));
        historyOrdersSync.setHour(Integer.parseInt(DateUtils.format(placeOrderTime, "yyyyMMddHH")));
        historyOrdersSync.setUpdateTime(now);
        historyOrdersSyncMapper.insert(historyOrdersSync);
        //3.已存在服务单的订单写入服务单同步表history_orders_serve_sync
        OrdersServe ordersServe = ordersServeMapper.selectById(orders.getId());
        if (ObjectUtil.isNotNull(ordersServe)) {
            HistoryOrdersServeSync historyOrdersServeSync = BeanUtil.toBean(ordersServe, HistoryOrdersServeSync.class);
            //服务单状态：订单完成3服务完成，订单关闭4
            historyOrdersServeSync.setServeStatus(finished ? 3 : 4);
            historyOrdersServeSync.setSortTime(now.plusDays(15));
            historyOrdersServeSync.setUpdateTime(now);
            historyOrdersServeSyncMapper.insert(historyOrdersServeSync);
        }
    }
}
