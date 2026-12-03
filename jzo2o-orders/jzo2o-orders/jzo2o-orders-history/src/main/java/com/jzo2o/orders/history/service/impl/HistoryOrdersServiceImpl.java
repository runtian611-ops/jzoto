package com.jzo2o.orders.history.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.jzo2o.common.model.PageResult;
import com.jzo2o.common.utils.CollUtils;
import com.jzo2o.mysql.utils.PageHelperUtils;
import com.jzo2o.orders.base.model.domain.HistoryOrdersServeSync;
import com.jzo2o.orders.base.model.domain.HistoryOrdersSync;
import com.jzo2o.orders.base.mapper.HistoryOrdersServeSyncMapper;
import com.jzo2o.orders.base.mapper.HistoryOrdersSyncMapper;
import com.jzo2o.orders.history.mapper.HistoryOrdersMapper;
import com.jzo2o.orders.history.mapper.HistoryOrdersServeMapper;
import com.jzo2o.orders.history.model.domain.HistoryOrders;
import com.jzo2o.orders.history.model.domain.HistoryOrdersServe;
import com.jzo2o.orders.history.model.dto.request.HistoryOrdersPageQueryReqDTO;
import com.jzo2o.orders.history.model.dto.response.HistoryOrdersResDTO;
import com.jzo2o.orders.history.service.IHistoryOrdersService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/**
 * <p>
 * 历史订单服务实现类
 * </p>
 *
 * @author itcast
 */
@Slf4j
@Service
public class HistoryOrdersServiceImpl extends ServiceImpl<HistoryOrdersMapper, HistoryOrders> implements IHistoryOrdersService {

    @Resource
    private HistoryOrdersSyncMapper historyOrdersSyncMapper;
    @Resource
    private HistoryOrdersServeSyncMapper historyOrdersServeSyncMapper;
    @Resource
    private HistoryOrdersServeMapper historyOrdersServeMapper;

    /**
     * 运营端分页查询历史订单
     *
     * @param pageQueryReqDTO 分页查询参数
     * @return 历史订单分页结果
     */
    @Override
    public PageResult<HistoryOrdersResDTO> queryForPage(HistoryOrdersPageQueryReqDTO pageQueryReqDTO) {
        //查询jzo2o-orders-history库history_orders表
        PageResult<HistoryOrders> pageResult = PageHelperUtils.selectPage(pageQueryReqDTO, () -> baseMapper.selectList(Wrappers.<HistoryOrders>lambdaQuery()
                .eq(ObjectUtil.isNotEmpty(pageQueryReqDTO.getId()), HistoryOrders::getId, pageQueryReqDTO.getId())
                .eq(ObjectUtil.isNotEmpty(pageQueryReqDTO.getUserId()), HistoryOrders::getUserId, pageQueryReqDTO.getUserId())
                .eq(ObjectUtil.isNotEmpty(pageQueryReqDTO.getContactsPhone()), HistoryOrders::getContactsPhone, pageQueryReqDTO.getContactsPhone())
                .like(ObjectUtil.isNotEmpty(pageQueryReqDTO.getServeItemName()), HistoryOrders::getServeItemName, pageQueryReqDTO.getServeItemName())
                .eq(ObjectUtil.isNotEmpty(pageQueryReqDTO.getServeProviderId()), HistoryOrders::getServeProviderId, pageQueryReqDTO.getServeProviderId())
                .eq(ObjectUtil.isNotEmpty(pageQueryReqDTO.getOrdersStatus()), HistoryOrders::getOrdersStatus, pageQueryReqDTO.getOrdersStatus())
                .ge(ObjectUtil.isNotEmpty(pageQueryReqDTO.getMinPlaceOrderDay()), HistoryOrders::getDay, pageQueryReqDTO.getMinPlaceOrderDay())
                .le(ObjectUtil.isNotEmpty(pageQueryReqDTO.getMaxPlaceOrderDay()), HistoryOrders::getDay, pageQueryReqDTO.getMaxPlaceOrderDay())
                .orderByDesc(HistoryOrders::getPlaceOrderTime)));
        return PageResult.of(pageResult, HistoryOrdersResDTO.class);
    }

    /**
     * 批量保存历史订单同步数据
     *
     * @param data 历史订单同步数据
     */
    @Override
    public void saveHistoryOrdersSync(List<HistoryOrdersSync> data) {
        if (CollUtils.isEmpty(data)) {
            return;
        }
        data.forEach(historyOrdersSync -> {
            //存在则更新（订单完成后再关闭的场景），不存在则新增
            HistoryOrdersSync exist = historyOrdersSyncMapper.selectById(historyOrdersSync.getId());
            if (ObjectUtil.isNull(exist)) {
                historyOrdersSyncMapper.insert(historyOrdersSync);
            } else {
                historyOrdersSyncMapper.updateById(historyOrdersSync);
            }
        });
    }

    /**
     * 批量删除历史订单同步数据
     *
     * @param ids 订单id列表
     */
    @Override
    public void deleteHistoryOrdersSync(List<Long> ids) {
        if (CollUtils.isEmpty(ids)) {
            return;
        }
        ids.forEach(id -> historyOrdersSyncMapper.deleteById(id));
    }

    /**
     * 批量保存历史服务单同步数据
     *
     * @param data 历史服务单同步数据
     */
    @Override
    public void saveHistoryOrdersServeSync(List<HistoryOrdersServeSync> data) {
        if (CollUtils.isEmpty(data)) {
            return;
        }
        data.forEach(historyOrdersServeSync -> {
            //存在则更新，不存在则新增
            HistoryOrdersServeSync exist = historyOrdersServeSyncMapper.selectById(historyOrdersServeSync.getId());
            if (ObjectUtil.isNull(exist)) {
                historyOrdersServeSyncMapper.insert(historyOrdersServeSync);
            } else {
                historyOrdersServeSyncMapper.updateById(historyOrdersServeSync);
            }
        });
    }

    /**
     * 批量删除历史服务单同步数据
     *
     * @param ids 订单id列表
     */
    @Override
    public void deleteHistoryOrdersServeSync(List<Long> ids) {
        if (CollUtils.isEmpty(ids)) {
            return;
        }
        ids.forEach(id -> historyOrdersServeSyncMapper.deleteById(id));
    }

    /**
     * 每日历史订单迁移任务，将同步表（history_orders_sync/history_orders_serve_sync）中
     * sort_time小于等于昨天的数据迁移到历史订单表（history_orders/history_orders_serve）
     */
    @Override
    public void migrateHistoryOrders() {
        //迁移时间点：昨天24点
        Date yesterday = Date.from(LocalDate.now().minusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant());
        //1.迁移history_orders_sync到history_orders
        List<HistoryOrdersSync> ordersSyncList = historyOrdersSyncMapper.selectList(Wrappers.<HistoryOrdersSync>lambdaQuery()
                .le(HistoryOrdersSync::getSortTime, yesterday));
        if (CollUtils.isNotEmpty(ordersSyncList)) {
            List<HistoryOrders> historyOrdersList = BeanUtil.copyToList(ordersSyncList, HistoryOrders.class);
            //批量保存历史订单
            this.saveBatch(historyOrdersList);
            //删除同步表数据
            ordersSyncList.forEach(historyOrdersSync -> historyOrdersSyncMapper.deleteById(historyOrdersSync.getId()));
            log.info("history_orders_sync迁移到history_orders，数量：{}", ordersSyncList.size());
        }
        //2.迁移history_orders_serve_sync到history_orders_serve
        List<HistoryOrdersServeSync> serveSyncList = historyOrdersServeSyncMapper.selectList(Wrappers.<HistoryOrdersServeSync>lambdaQuery()
                .le(HistoryOrdersServeSync::getSortTime, yesterday));
        if (CollUtils.isNotEmpty(serveSyncList)) {
            List<HistoryOrdersServe> historyOrdersServeList = BeanUtil.copyToList(serveSyncList, HistoryOrdersServe.class);
            //批量保存历史服务单
            historyOrdersServeList.forEach(historyOrdersServeMapper::insert);
            //删除同步表数据
            serveSyncList.forEach(historyOrdersServeSync -> historyOrdersServeSyncMapper.deleteById(historyOrdersServeSync.getId()));
            log.info("history_orders_serve_sync迁移到history_orders_serve，数量：{}", serveSyncList.size());
        }
    }
}
