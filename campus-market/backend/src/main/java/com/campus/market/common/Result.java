package com.campus.market.common;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一接口响应结构：{ code, message, data }
 * 课程约定：HTTP 状态统一 200，业务结果以 body.code 为准
 * 对应笔记：开发环境与基础 2.3、商品管理 3.2
 */
@Data
public class Result<T> implements Serializable {

    private int code;
    private String message;
    private T data;

    public static <T> Result<T> ok(T data) {
        Result<T> r = new Result<>();
        r.code = 200;
        r.message = "success";
        r.data = data;
        return r;
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(int code, String message) {
        Result<T> r = new Result<>();
        r.code = code;
        r.message = message;
        r.data = null;
        return r;
    }
}
