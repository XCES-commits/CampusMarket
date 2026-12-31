package com.campus.market;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 校园二手交易平台后端启动入口
 * 对应笔记：开发环境与基础 2.1、商品管理 8.2
 */
@SpringBootApplication
@MapperScan("com.campus.market.mapper")
public class MarketApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarketApplication.class, args);
    }
}
