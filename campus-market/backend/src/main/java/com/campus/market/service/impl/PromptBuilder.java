package com.campus.market.service.impl;

import com.campus.market.entity.AiAssistRequest;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 提示词构造：只发送白名单字段，绝不携带用户身份、昵称、手机号、学号等隐私
 */
@Component
public class PromptBuilder {

    public String build(AiAssistRequest request) {
        String keywords = StringUtils.hasText(request.getKeywords()) ? request.getKeywords().trim() : "无";
        return """
                你是校园二手交易平台的商品文案助手。请根据以下信息生成商品描述和标签。
                只输出严格 JSON 对象，不要 Markdown 代码块，不要任何解释文字：
                {"description":"...","tags":["标签1","标签2"]}
                要求：
                1. description 为中文，20-300 字，如实描述，不夸大、不虚构功能或成色，不含 HTML 标签；
                2. tags 为 1-5 个中文标签，每个不超过 20 字，不含 HTML 标签、不含隐私信息；
                3. 仅可使用下面给出的字段，不要臆造品牌、型号、学号、姓名、手机号、宿舍号。
                商品标题：%s
                分类 ID：%d
                价格：%s 元
                成色：%s
                补充关键词：%s
                """.formatted(
                request.getTitle().trim(),
                request.getCategoryId(),
                request.getPrice().toPlainString(),
                request.getConditionLabel(),
                keywords);
    }
}
