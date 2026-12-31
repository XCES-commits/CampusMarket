package com.campus.market.entity;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

/**
 * AI 发布助手请求（对应笔记：AI 发布助手 2；C 冻结契约第五节）
 * 只含白名单字段，禁止传用户昵称/手机号/学号等隐私
 */
@Data
public class AiAssistRequest {

    @NotBlank(message = "商品标题不能为空")
    @Size(min = 2, max = 100, message = "商品标题需为 2-100 个字符")
    private String title;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    @NotNull(message = "价格不能为空")
    @DecimalMin(value = "0.01", message = "价格必须大于 0")
    @Digits(integer = 8, fraction = 2, message = "价格最多两位小数")
    private BigDecimal price;

    @NotBlank(message = "成色不能为空")
    @Pattern(regexp = "全新|九成新|八成新|七成新|六成新", message = "成色必须是：全新/九成新/八成新/七成新/六成新")
    private String conditionLabel;

    @Size(max = 100, message = "补充关键词不能超过 100 个字符")
    private String keywords;
}
