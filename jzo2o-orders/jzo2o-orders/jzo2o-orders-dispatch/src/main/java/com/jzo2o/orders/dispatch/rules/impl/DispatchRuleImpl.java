package com.jzo2o.orders.dispatch.rules.impl;

import cn.hutool.json.JSONUtil;
import com.jzo2o.common.utils.CollUtils;
import com.jzo2o.orders.base.constants.RedisConstants;
import com.jzo2o.orders.base.properties.DispatchProperties;
import com.jzo2o.orders.base.utils.ServeTimeUtils;
import com.jzo2o.orders.dispatch.model.dto.ServeProviderDTO;
import com.jzo2o.orders.dispatch.rules.IDispatchRule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 派单过滤规则实现：
 * 1.过滤掉接单数达到上限的服务者
 * 2.过滤掉服务时间冲突的服务者
 */
@Slf4j
@Component
public class DispatchRuleImpl implements IDispatchRule {

    @Resource
    private RedisTemplate redisTemplate;

    @Resource
    private DispatchProperties dispatchProperties;

    @Override
    public List<ServeProviderDTO> filter(List<ServeProviderDTO> serveProviderDTOS, Integer serveItemNum, LocalDateTime serveStartTime) {
        if (CollUtils.isEmpty(serveProviderDTOS)) {
            return serveProviderDTOS;
        }
        //预约时间对应的服务时间，用于时间冲突过滤
        int serveTime = ServeTimeUtils.getServeTimeInt(serveStartTime);
        return serveProviderDTOS.stream().filter(serveProviderDTO -> {
            //服务状态hash key，格式：PROVIDER:SERVE_STATE:{序号}
            String key = String.format(RedisConstants.RedisKey.SERVE_PROVIDER_STATE, serveProviderDTO.getId() % 10);
            //1.接单数上限校验，机构端和服务端上限不同
            Integer limit = serveProviderDTO.getServeProviderType() == 3 ?
                    dispatchProperties.getServeTaskNumOrInstitution() :
                    dispatchProperties.getServeTaskNumOfServe();
            Object num = redisTemplate.opsForHash().get(key, serveProviderDTO.getId() + "_num");
            int acceptanceNum = num == null ? 0 : Integer.parseInt(num.toString());
            if (acceptanceNum + serveItemNum > limit) {
                log.debug("服务者{}接单数达到上限，过滤", serveProviderDTO.getId());
                return false;
            }
            //2.服务时间冲突校验，如果服务者在该预约时间已有接单则过滤
            Object times = redisTemplate.opsForHash().get(key, serveProviderDTO.getId() + "_times");
            if (times != null) {
                List<Integer> serveTimes = JSONUtil.parseArray(times.toString()).toList(Integer.class);
                if (serveTimes.contains(serveTime)) {
                    log.debug("服务者{}服务时间冲突，过滤", serveProviderDTO.getId());
                    return false;
                }
            }
            return true;
        }).collect(Collectors.toList());
    }
}
