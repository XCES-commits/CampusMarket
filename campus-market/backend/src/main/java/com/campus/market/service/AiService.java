package com.campus.market.service;

import com.campus.market.entity.AiAssistRequest;
import com.campus.market.entity.AiSuggestion;

/**
 * AI 发布助手业务接口（对应笔记：AI 发布助手 1-5）
 * 只返回建议，绝不写数据库
 */
public interface AiService {

    AiSuggestion assist(AiAssistRequest request, Long userId);
}
