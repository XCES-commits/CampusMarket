package com.campus.market.controller;

import com.campus.market.auth.UserContext;
import com.campus.market.common.Result;
import com.campus.market.entity.AiAssistRequest;
import com.campus.market.entity.AiSuggestion;
import com.campus.market.service.AiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 发布助手接口（对应笔记：AI 发布助手 2/4；C 冻结契约第五节）
 * 仅返回描述与标签建议，不写数据库；须经前端预览→编辑→人工确认→保存商品才入库
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiService aiService;

    @PostMapping("/publish-assist")
    public Result<AiSuggestion> publishAssist(@Valid @RequestBody AiAssistRequest request) {
        return Result.ok(aiService.assist(request, UserContext.getUserId()));
    }
}
