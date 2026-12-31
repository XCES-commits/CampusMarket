package com.campus.market.entity;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 下单请求（对应笔记：交易闭环 5.1；C 冻结契约第三节）
 * 买家 ID 一律从 token 解析，不接收前端传值
 */
@Data
public class OrderCreateRequest {

    @NotNull(message = "商品 ID 不能为空")
    private Long productId;

    @Size(max = 255, message = "备注不能超过 255 个字符")
    private String remark;
}
