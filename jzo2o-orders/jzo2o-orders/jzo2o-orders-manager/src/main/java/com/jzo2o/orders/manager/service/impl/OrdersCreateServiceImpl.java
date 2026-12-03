package com.jzo2o.orders.manager.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.date.LocalDateTimeUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.jzo2o.api.customer.AddressBookApi;
import com.jzo2o.api.customer.dto.response.AddressBookResDTO;
import com.jzo2o.api.foundations.ServeApi;
import com.jzo2o.api.foundations.dto.response.ServeAggregationResDTO;
import com.jzo2o.api.market.CouponApi;
import com.jzo2o.api.market.dto.request.CouponUseReqDTO;
import com.jzo2o.api.market.dto.response.AvailableCouponsResDTO;
import com.jzo2o.api.market.dto.response.CouponUseResDTO;
import com.jzo2o.api.trade.NativePayApi;
import com.jzo2o.api.trade.TradingApi;
import com.jzo2o.api.trade.dto.request.NativePayReqDTO;
import com.jzo2o.api.trade.dto.response.NativePayResDTO;
import com.jzo2o.api.trade.dto.response.TradingResDTO;
import com.jzo2o.api.trade.enums.PayChannelEnum;
import com.jzo2o.api.trade.enums.TradingStateEnum;
import com.jzo2o.common.expcetions.ForbiddenOperationException;
import com.jzo2o.common.model.msg.TradeStatusMsg;
import com.jzo2o.common.utils.DateUtils;
import com.jzo2o.mvc.utils.UserContext;
import com.jzo2o.orders.base.config.OrderStateMachine;
import com.jzo2o.orders.base.constants.RedisConstants;
import com.jzo2o.orders.base.enums.OrderPayStatusEnum;
import com.jzo2o.orders.base.enums.OrderStatusChangeEventEnum;
import com.jzo2o.orders.base.enums.OrderStatusEnum;
import com.jzo2o.orders.base.mapper.OrdersMapper;
import com.jzo2o.orders.base.model.domain.Orders;
import com.jzo2o.orders.base.model.dto.OrderSnapshotDTO;
import com.jzo2o.orders.base.service.IOrdersDiversionCommonService;
import com.jzo2o.orders.manager.model.dto.request.OrdersPayReqDTO;
import com.jzo2o.orders.manager.model.dto.request.PlaceOrderReqDTO;
import com.jzo2o.orders.manager.model.dto.response.OrdersPayResDTO;
import com.jzo2o.orders.manager.model.dto.response.PlaceOrderResDTO;
import com.jzo2o.orders.manager.porperties.TradeProperties;
import com.jzo2o.orders.manager.service.IOrdersCreateService;
import com.jzo2o.redis.annotations.Lock;
import io.seata.spring.annotation.GlobalTransactional;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 下单服务类
 * </p>
 *
 * @author itcast
 * @since 2023-07-10
 */
@Slf4j
@Service
public class OrdersCreateServiceImpl extends ServiceImpl<OrdersMapper, Orders> implements IOrdersCreateService {

    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    private ServeApi serveApi;

    @Autowired
    private AddressBookApi addressBookApi;

    @Autowired
    private NativePayApi nativePayApi;

    @Autowired
    private TradingApi tradingApi;

    @Autowired
    private TradeProperties tradeProperties;

    @Autowired
    private CouponApi couponApi;

    @Autowired
    private OrderStateMachine orderStateMachine;

    @Autowired
    private IOrdersDiversionCommonService ordersDiversionCommonService;

    /**
     * 注入自身的代理对象, 用于调用事务方法(直接调用 this 不走代理, 事务不生效)
     */
    @Lazy
    @Autowired
    private IOrdersCreateService owner;

    /**
     * 创建订单
     *
     * @param placeOrderReqDTO 订单参数
     * @return 订单id
     */
    @Override
    public PlaceOrderResDTO placeOrder(PlaceOrderReqDTO placeOrderReqDTO) {
        //通过代理对象调用加锁方法, 确保@Lock切面生效
        return owner.placeOrder(UserContext.currentUserId(), placeOrderReqDTO);
    }

    /**
     * 创建订单
     *
     * @param userId           登录用户id
     * @param placeOrderReqDTO 订单参数
     * @return 订单id
     */
    @Override
    @Lock(formatter = "ORDERS:CREATE:LOCK:#{userId}:#{placeOrderReqDTO.serveId}", time = 30, waitTime = 1, unlock = false)
    public PlaceOrderResDTO placeOrder(Long userId, PlaceOrderReqDTO placeOrderReqDTO) {
        //1. 调用运营微服务, 根据服务id查询
        ServeAggregationResDTO serveDto = serveApi.findById(placeOrderReqDTO.getServeId());
        if (ObjectUtil.isNull(serveDto) || serveDto.getSaleStatus() != 2) {
            throw new ForbiddenOperationException("服务不存在或者状态有误");
        }

        //2. 调用customer微服务, 根据地址id查询信息
        AddressBookResDTO addressDto = addressBookApi.detail(placeOrderReqDTO.getAddressBookId());
        if (ObjectUtil.isNull(addressDto)) {
            throw new ForbiddenOperationException("服务地址有误");
        }

        //3. 准备Orders实体类对象
        Orders orders = new Orders();
        orders.setId(generateOrderId());//订单id
        orders.setUserId(UserContext.currentUserId());//下单人id
        orders.setServeId(placeOrderReqDTO.getServeId());//服务id

        //运营数据微服务
        orders.setServeTypeId(serveDto.getServeTypeId());//服务类型id
        orders.setServeTypeName(serveDto.getServeTypeName());//服务类型名称
        orders.setServeItemId(serveDto.getServeItemId());//服务项id
        orders.setServeItemName(serveDto.getServeItemName());//服务项名称
        orders.setServeItemImg(serveDto.getServeItemImg());//服务项图片
        orders.setUnit(serveDto.getUnit());//服务单位
        orders.setPrice(serveDto.getPrice());//服务单价
        orders.setCityCode(serveDto.getCityCode());//城市编码

        orders.setOrdersStatus(0);//订单状态: 待支付
        orders.setPayStatus(2);//支付状态: 待支付

        orders.setPurNum(placeOrderReqDTO.getPurNum());//购买数量
        //总金额: 价格 * 购买数量
        orders.setTotalAmount(serveDto.getPrice().multiply(new BigDecimal(placeOrderReqDTO.getPurNum())));
        orders.setDiscountAmount(new BigDecimal(0));//优惠金额
        //实付金额 订单总金额 - 优惠金额
        orders.setRealPayAmount(orders.getTotalAmount().subtract(orders.getDiscountAmount()));

        //地址
        orders.setServeAddress(addressDto.getAddress());//服务详细地址
        orders.setContactsPhone(addressDto.getPhone());//联系人手机号
        orders.setContactsName(addressDto.getName());//联系人名字
        orders.setLon(addressDto.getLon());//经度
        orders.setLat(addressDto.getLat());//纬度

        orders.setServeStartTime(placeOrderReqDTO.getServeStartTime());//服务开始时间
        orders.setDisplay(1);//用户端是否展示 1 展示
        //排序字段: 服务开始时间戳 + 订单id后5位
        orders.setSortBy(LocalDateTimeUtil.toEpochMilli(placeOrderReqDTO.getServeStartTime()) + orders.getId() % 100000);

        //4. 保存到数据表
        if (ObjectUtil.isNull(placeOrderReqDTO.getCouponId())) {
            //没有使用优惠券
            owner.saveOrders(orders);
        } else {
            //使用了优惠券
            owner.saveOrdersWithCoupon(orders, placeOrderReqDTO.getCouponId());
        }

        //5.返回
        return new PlaceOrderResDTO(orders.getId());
    }

    /**
     * 保存订单
     *
     * @param orders 订单
     */
    @Override
    @Transactional
    public void saveOrders(Orders orders) {
        //保存到数据表
        this.save(orders);

        //构建快照
        OrderSnapshotDTO orderSnapshotDTO = BeanUtil.toBean(this.getById(orders.getId()), OrderSnapshotDTO.class);

        //启动状态机
        orderStateMachine.start(orders.getUserId(), orders.getId().toString(), orderSnapshotDTO);
    }

    /**
     * 保存订单(带优惠券)
     *
     * @param orders   订单信息
     * @param couponId 优惠券id
     */
    @Override
    @GlobalTransactional
    public void saveOrdersWithCoupon(Orders orders, Long couponId) {
        //1. 调用优惠券微服务核销优惠券
        CouponUseReqDTO couponUseReqDTO = new CouponUseReqDTO();
        couponUseReqDTO.setId(couponId);//优惠券id
        couponUseReqDTO.setOrdersId(orders.getId());//订单id
        couponUseReqDTO.setTotalAmount(orders.getTotalAmount());//总金额
        CouponUseResDTO couponUseResDTO = couponApi.use(couponUseReqDTO);

        //2. 修改订单的优惠金额和实付金额
        BigDecimal discountAmount = couponUseResDTO.getDiscountAmount();
        orders.setDiscountAmount(discountAmount);//优惠金额
        orders.setRealPayAmount(orders.getTotalAmount().subtract(discountAmount));//实付金额

        //3. 创建订单
        this.save(orders);

        //构建快照
        OrderSnapshotDTO orderSnapshotDTO = BeanUtil.toBean(this.getById(orders.getId()), OrderSnapshotDTO.class);

        //启动状态机
        orderStateMachine.start(orders.getUserId(), orders.getId().toString(), orderSnapshotDTO);
    }

    /**
     * 获取可用优惠券
     *
     * @param serveId 服务项目id
     * @param purNum  购买数量
     * @return 可用优惠券
     */
    @Override
    public List<AvailableCouponsResDTO> getAvailableCoupons(Long serveId, Integer purNum) {
        // 1.获取服务
        ServeAggregationResDTO serveResDTO = serveApi.findById(serveId);
        if (serveResDTO == null || serveResDTO.getSaleStatus() != 2) {
            throw new ForbiddenOperationException("服务不可用");
        }

        // 2.计算订单总金额
        BigDecimal totalAmount = serveResDTO.getPrice().multiply(new BigDecimal(purNum));

        // 3.获取可用优惠券,并返回优惠券列表
        List<AvailableCouponsResDTO> available = couponApi.getAvailable(totalAmount);
        return available;
    }

    /**
     * 订单支付
     *
     * @param id               订单id
     * @param ordersPayReqDTO 支付请求对象
     * @return 支付响应
     */
    @Override
    public OrdersPayResDTO pay(Long id, OrdersPayReqDTO ordersPayReqDTO) {
        //1. 根据订单id查询订单信息,如果订单不存在,直接返回错误
        Orders orders = this.getById(id);
        if (ObjectUtil.isNull(orders)) {
            throw new ForbiddenOperationException("订单不存在");
        }

        //2. 查询订单支付状态,如果是已经支付,直接返回错误
        //transaction_id: 只有支付成功,才会有这个号
        if (orders.getPayStatus() == 4 && StringUtils.isNotEmpty(orders.getTransactionId())) {
            throw new ForbiddenOperationException("订单已经支付了");
        }

        //3. 调用支付微服务,获取二维码
        NativePayReqDTO nativePayReqDTO = new NativePayReqDTO();
        nativePayReqDTO.setProductAppId("jzo2o.orders");//业务系统标识
        nativePayReqDTO.setProductOrderNo(id);//业务系统订单号
        nativePayReqDTO.setTradingChannel(ordersPayReqDTO.getTradingChannel());//支付渠道
        nativePayReqDTO.setTradingAmount(orders.getRealPayAmount());//支付金额
        nativePayReqDTO.setMemo(orders.getServeItemName());//备注

        //根据交易渠道设置商户号
        if (ObjectUtil.equal(ordersPayReqDTO.getTradingChannel(), PayChannelEnum.WECHAT_PAY)) {
            nativePayReqDTO.setEnterpriseId(tradeProperties.getWechatEnterpriseId());//微信商户号
        }
        if (ObjectUtil.equal(ordersPayReqDTO.getTradingChannel(), PayChannelEnum.ALI_PAY)) {
            nativePayReqDTO.setEnterpriseId(tradeProperties.getAliEnterpriseId());//阿里商户号
        }

        //原有的交易渠道不为空,而且跟刚刚传入交易渠道不一样
        if (StringUtils.isNotEmpty(orders.getTradingChannel())
                && !StringUtils.equals(orders.getTradingChannel(), ordersPayReqDTO.getTradingChannel().toString())) {
            nativePayReqDTO.setChangeChannel(true);//是否改变交易渠道
        } else {
            nativePayReqDTO.setChangeChannel(false);//是否改变交易渠道
        }
        NativePayResDTO payResDTO = nativePayApi.createDownLineTrading(nativePayReqDTO);

        //4. 更新订单表数据(支付服务交易单号 支付渠道)
        orders.setTradingOrderNo(payResDTO.getTradingOrderNo());//支付服务交易单号
        orders.setTradingChannel(payResDTO.getTradingChannel());//支付渠道
        this.updateById(orders);

        //5. 封装返回结果
        OrdersPayResDTO ordersPayResDTO = BeanUtil.copyProperties(payResDTO, OrdersPayResDTO.class);
        ordersPayResDTO.setPayStatus(2);//支付状态: 未支付
        return ordersPayResDTO;
    }

    /**
     * 请求支付服务查询支付结果
     *
     * @param id 订单id
     * @return 支付结果
     */
    @Override
    public OrdersPayResDTO getPayResultFromTradServer(Long id) {
        //1. 根据订单id查询订单信息,如果订单不存在,直接返回错误
        Orders orders = this.getById(id);
        if (ObjectUtil.isNull(orders)) {
            throw new ForbiddenOperationException("订单不存在");
        }

        //2. 如果订单的支付状态是待支付 并且 支付服务交易单号 不为空  调用支付服务查询订单支付状态
        if (orders.getPayStatus() == 2 && orders.getTradingOrderNo() != null) {
            //调用支付服务查询订单支付状态
            TradingResDTO tradingResDTO = tradingApi.findTradResultByTradingOrderNo(orders.getTradingOrderNo());
            //根据支付服务返回的状态修改订单表中字段(订单状态、支付状态、第三方支付交易号)
            //交易状态: 2-付款中 3-付款失败 4-已结算 5-取消订单
            TradingStateEnum tradingState = tradingResDTO.getTradingState();

            if (ObjectUtil.equal(tradingState, TradingStateEnum.YJS)) {
                // 修改订单状态和支付状态
                OrderSnapshotDTO orderSnapshotDTO = OrderSnapshotDTO.builder()
                        .payTime(LocalDateTime.now())
                        .tradingOrderNo(tradingResDTO.getTradingOrderNo())
                        .tradingChannel(tradingResDTO.getTradingChannel())
                        .thirdOrderId(tradingResDTO.getTransactionId())
                        .build();
                //通过状态机变更订单状态
                orderStateMachine.changeStatus(orders.getUserId(), orders.getId().toString(), OrderStatusChangeEventEnum.PAYED, orderSnapshotDTO);
            } else {
                //todo 其它情况暂不处理,应该每种都对应一个处理器
            }
        }

        //3. 查询最新订单信息并返回结果
        Orders newOrders = this.getById(id);
        OrdersPayResDTO ordersPayResDTO = new OrdersPayResDTO();
        ordersPayResDTO.setProductOrderNo(newOrders.getId());//业务系统订单号
        ordersPayResDTO.setTradingOrderNo(newOrders.getTradingOrderNo());//交易系统订单号
        ordersPayResDTO.setTradingChannel(newOrders.getTradingChannel());//支付渠道
        ordersPayResDTO.setPayStatus(newOrders.getPayStatus());//支付状态
        return ordersPayResDTO;
    }

    /**
     * 支付成功
     *
     * @param tradeStatusMsg 交易消息
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void paySuccess(TradeStatusMsg tradeStatusMsg) {
        //1.查询订单
        Orders orders = this.getById(tradeStatusMsg.getProductOrderNo());
        //订单已经支付过或未支付成功，不再处理
        if (ObjectUtil.notEqual(orders.getOrdersStatus(), OrderStatusEnum.NO_PAY.getStatus())) {
            return;
        }

        //2.构建订单快照
        OrderSnapshotDTO orderSnapshotDTO = OrderSnapshotDTO.builder()
                .payTime(LocalDateTime.now())
                .tradingOrderNo(tradeStatusMsg.getTradingOrderNo())
                .tradingChannel(tradeStatusMsg.getTradingChannel())
                .thirdOrderId(tradeStatusMsg.getTransactionId())
                .build();

        //3.通过状态机变更订单状态: 待支付 -> 派单中
        orderStateMachine.changeStatus(orders.getUserId(), orders.getId().toString(), OrderStatusChangeEventEnum.PAYED, orderSnapshotDTO);

        //4.订单分流（写入抢单池，距预约时间间隔小于配置值再写入派单池）
        ordersDiversionCommonService.diversion(orders);
    }

    /**
     * 生成订单id
     *
     * @return 订单id 19位：2位年+2位月+2位日+13位序号(自增)
     */
    private Long generateOrderId() {
        //1. 2位年+2位月+2位日
        Long yyMMdd = DateUtils.getFormatDate(LocalDateTime.now(), "yyMMdd");

        //2. 自增数字  1 2
        Long num = redisTemplate.opsForValue().increment(RedisConstants.Lock.ORDERS_SHARD_KEY_ID_GENERATOR, 1);//1 代表的是每次增长量为1

        //3. 组装返回
        return yyMMdd * 10000000000000L + num;
    }
}
