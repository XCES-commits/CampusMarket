package com.campus.market.common.exception;

/**
 * 业务状态码常量，前后端统一口径
 * 对应笔记：交易闭环 1.3、商品管理 2.3
 */
public interface ErrorCode {

    int OK = 200;
    int BAD_REQUEST = 400;
    int UNAUTHORIZED = 401;
    int FORBIDDEN = 403;
    int NOT_FOUND = 404;
    int CONFLICT = 409;
    int INTERNAL_ERROR = 500;
}
