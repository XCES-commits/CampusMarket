package com.campus.market.entity;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * AI 发布助手建议（对应笔记：AI 发布助手 2；C 冻结契约第五节）
 * 仅返回建议，不写数据库；前端须经预览→编辑→人工确认→保存商品才入库
 */
@Data
public class AiSuggestion implements Serializable {

    /** 商品描述建议：非空且不超过 500 字 */
    private String description;

    /** 标签建议：1-5 个，每个不超过 20 字，去重且不含 HTML */
    private List<String> tags;

    /** 是否走了离线降级模板 */
    private boolean degraded;

    /** 正常为 null；降级为 AI_DISABLED/AI_TIMEOUT/AI_ERROR/AI_QUOTA/AI_INVALID_RESPONSE */
    private String reason;
}
