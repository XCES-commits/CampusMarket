package com.campus.market.service.impl;

import com.campus.market.common.exception.AiCallException;
import com.campus.market.service.AiClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 兼容格式的后端大模型客户端（对应笔记：AI 发布助手 1/3/5）
 * 密钥只从后端环境变量读取（AI_API_KEY），绝不写入前端、Git 或日志
 */
@Component
public class AiClientImpl implements AiClient {

    private static final String DEFAULT_ENDPOINT = "https://api.openai.com/v1/chat/completions";
    private static final String DEFAULT_MODEL = "gpt-4o-mini";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final String apiKey;
    private final String endpoint;
    private final String model;
    private final Duration timeout;

    public AiClientImpl(@Value("${ai.api-key:}") String apiKey,
                        @Value("${ai.base-url:}") String baseUrl,
                        @Value("${ai.model:}") String model,
                        @Value("${ai.timeout-seconds:15}") long timeoutSeconds) {
        this.apiKey = apiKey;
        this.endpoint = resolveEndpoint(baseUrl);
        this.model = StringUtils.hasText(model) ? model : DEFAULT_MODEL;
        this.timeout = Duration.ofSeconds(Math.max(1, timeoutSeconds));
    }

    @Override
    public String call(String prompt) throws AiCallException {
        if (!StringUtils.hasText(apiKey)) {
            throw new AiCallException("AI_DISABLED", "未配置 AI_API_KEY，使用离线模板");
        }

        try {
            String body = MAPPER.writeValueAsString(Map.of(
                    "model", model,
                    "messages", List.of(
                            Map.of("role", "system", "content", "你是校园二手交易平台的商品文案助手，只输出严格 JSON。"),
                            Map.of("role", "user", "content", prompt)),
                    "temperature", 0.7));

            HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint))
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpClient client = HttpClient.newBuilder().connectTimeout(timeout).build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

            int status = response.statusCode();
            if (status == 401 || status == 403 || status == 429) {
                throw new AiCallException("AI_QUOTA", "模型鉴权或额度不可用（HTTP " + status + "）");
            }
            if (status < 200 || status >= 300) {
                throw new AiCallException("AI_ERROR", "模型调用失败（HTTP " + status + "）");
            }

            JsonNode root = MAPPER.readTree(response.body());
            JsonNode content = root.at("/choices/0/message/content");
            if (!content.isTextual()) {
                throw new AiCallException("AI_INVALID_RESPONSE", "模型返回缺少 choices[0].message.content");
            }
            return content.asText();
        } catch (AiCallException e) {
            throw e;
        } catch (java.net.http.HttpTimeoutException e) {
            throw new AiCallException("AI_TIMEOUT", "模型调用超时", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiCallException("AI_ERROR", "模型调用被中断", e);
        } catch (Exception e) {
            throw new AiCallException("AI_ERROR", "模型连接异常", e);
        }
    }

    /** 兼容只填写 base-url（如 .../v1）或完整 completions 地址两种情况 */
    private String resolveEndpoint(String baseUrl) {
        if (!StringUtils.hasText(baseUrl)) {
            return DEFAULT_ENDPOINT;
        }
        String trimmed = baseUrl.trim().replaceAll("/+$", "");
        return trimmed.endsWith("/chat/completions") ? trimmed : trimmed + "/chat/completions";
    }
}
