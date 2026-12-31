package com.campus.market.controller;

import com.campus.market.common.Result;
import com.campus.market.common.exception.BizException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 连通性检查接口 GET /api/hello
 * 对应笔记：开发环境与基础 2.2、商品管理 8.3
 */
@RestController
@RequestMapping("/api")
public class HelloController {

    @GetMapping("/hello")
    public Result<Map<String, String>> hello(@RequestParam(required = false) String name) {
        String target = (name == null) ? "同学" : name;
        if (target.isBlank() || target.length() > 20) {
            throw new BizException(400, "name 不能为空且长度不能超过 20 个字符");
        }
        Map<String, String> data = new LinkedHashMap<>();
        data.put("greeting", "你好，" + target + "，欢迎来到校园二手交易平台！");
        data.put("course", "Java 全栈实训");
        data.put("stage", "基础阶段");
        return Result.ok(data);
    }
}
