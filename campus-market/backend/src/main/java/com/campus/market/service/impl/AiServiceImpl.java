package com.campus.market.service.impl;

import com.campus.market.common.exception.AiCallException;
import com.campus.market.common.exception.BizException;
import com.campus.market.common.exception.ErrorCode;
import com.campus.market.entity.AiAssistRequest;
import com.campus.market.entity.AiSuggestion;
import com.campus.market.service.AiClient;
import com.campus.market.service.AiService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * AI 发布助手编排（对应笔记：AI 发布助手 2/3/5；C 冻结契约第五节）
 * 只返回建议，绝不写数据库；任何模型异常均降级为离线模板并返回可读 reason
 */
@Service
@RequiredArgsConstructor
public class AiServiceImpl implements AiService {

    private final AiClient aiClient;
    private final PromptBuilder promptBuilder;
    private final AiResponseValidator validator;
    private final OfflineAiTemplate offlineTemplate;

    @Override
    public AiSuggestion assist(AiAssistRequest request, Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
        }
        try {
            String raw = aiClient.call(promptBuilder.build(request));
            return validator.validate(raw);
        } catch (AiCallException e) {
            return offlineTemplate.build(request, e.getReason());
        }
    }
}
