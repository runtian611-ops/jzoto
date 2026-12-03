package com.jzo2o.orders.seize;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.annotation.EnableAspectJAutoProxy;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * @author itcast
 */
@SpringBootApplication
@EnableAspectJAutoProxy
@Slf4j
@EnableTransactionManagement
public class OrdersSeizeApplication {
    public static void main(String[] args) {
        new SpringApplicationBuilder(OrdersSeizeApplication.class)
                .build(args)
                .run(args);
        log.info("家政服务-抢单微服务启动");
    }
}
