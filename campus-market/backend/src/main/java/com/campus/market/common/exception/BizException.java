package com.campus.market.common.exception;

import lombok.Getter;

/**
 * 业务异常：由 GlobalExceptionHandler 转成 Result.fail(code, message)
 * 对应笔记：开发环境与基础 5.5、商品管理 8.8
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(String message) {
        this(ErrorCode.BAD_REQUEST, message);
    }
}
