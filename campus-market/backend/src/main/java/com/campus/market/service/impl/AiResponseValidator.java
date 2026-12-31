package com.campus.market.service.impl;

import com.campus.market.common.exception.AiCallException;
import com.campus.market.entity.AiSuggestion;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * AI 响应校验：JSON 解析 + 字段/长度/去重/HTML 校验（对应 C 冻结契约第五节边界 3）
 * 校验失败统一抛 AiCallException("AI_INVALID_RESPONSE")，由 AiServiceImpl 走离线降级
 */
@Component
public class AiResponseValidator {

    private static final Pattern HTML_TAG = Pattern.compile("<[^>]*>");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public AiSuggestion validate(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw new AiCallException("AI_INVALID_RESPONSE", "模型返回为空");
        }
        String json = stripCodeFence(raw.trim());
        JsonNode root;
        try {
            root = MAPPER.readTree(json);
        } catch (Exception e) {
            throw new AiCallException("AI_INVALID_RESPONSE", "模型返回不是合法 JSON", e);
        }
        if (root == null || !root.isObject()) {
            throw new AiCallException("AI_INVALID_RESPONSE", "模型返回结构错误");
        }

        JsonNode descNode = root.get("description");
        if (descNode == null || !descNode.isTextual()) {
            throw new AiCallException("AI_INVALID_RESPONSE", "模型返回缺少 description");
        }
        String description = descNode.asText().trim();
        if (description.isEmpty() || description.length() > 500 || HTML_TAG.matcher(description).find()) {
            throw new AiCallException("AI_INVALID_RESPONSE", "模型返回的 description 不符合约束");
        }

        JsonNode tagsNode = root.get("tags");
        if (tagsNode == null || !tagsNode.isArray()) {
            throw new AiCallException("AI_INVALID_RESPONSE", "模型返回缺少 tags");
        }
        Set<String> unique = new LinkedHashSet<>();
        for (JsonNode tag : tagsNode) {
            if (!tag.isTextual()) {
                throw new AiCallException("AI_INVALID_RESPONSE", "模型返回的标签格式错误");
            }
            String t = tag.asText().trim();
            if (t.isEmpty() || t.length() > 20 || HTML_TAG.matcher(t).find()) {
                throw new AiCallException("AI_INVALID_RESPONSE", "模型返回的标签不符合约束");
            }
            unique.add(t);
        }
        if (unique.isEmpty() || unique.size() > 5) {
            throw new AiCallException("AI_INVALID_RESPONSE", "模型返回的标签数量应为 1-5 个");
        }

        AiSuggestion suggestion = new AiSuggestion();
        suggestion.setDescription(description);
        suggestion.setTags(new ArrayList<>(unique));
        suggestion.setDegraded(false);
        suggestion.setReason(null);
        return suggestion;
    }

    /** 兼容模型偶发用 ```json ... ``` 包裹输出的情况 */
    private String stripCodeFence(String s) {
        if (!s.startsWith("```")) {
            return s;
        }
        int firstLine = s.indexOf('\n');
        if (firstLine < 0) {
            return s;
        }
        String body = s.substring(firstLine + 1).trim();
        if (body.endsWith("```")) {
            body = body.substring(0, body.length() - 3).trim();
        }
        return body;
    }
}
