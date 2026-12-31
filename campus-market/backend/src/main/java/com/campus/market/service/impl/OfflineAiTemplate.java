package com.campus.market.service.impl;

import com.campus.market.entity.AiAssistRequest;
import com.campus.market.entity.AiSuggestion;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 离线降级模板：模型未配置/超时/异常时仍生成可用的描述与标签，并明确 degraded=true + reason
 * 不伪造模型输出，不写数据库（对应 C 冻结契约第五节边界 6）
 */
@Component
public class OfflineAiTemplate {

    public AiSuggestion build(AiAssistRequest request, String reason) {
        String title = request.getTitle().trim();
        String condition = request.getConditionLabel();
        String price = request.getPrice().toPlainString();
        String keywords = StringUtils.hasText(request.getKeywords()) ? request.getKeywords().trim() : "";

        StringBuilder desc = new StringBuilder();
        desc.append(title).append("，").append(condition).append("，标价 ").append(price).append(" 元。");
        if (!keywords.isEmpty()) {
            desc.append("补充说明：").append(keywords).append("。");
        }
        desc.append("校园闲置转让，成色与功能以实物为准，支持宿舍楼下当面看货交易，欢迎同学联系。");
        String description = desc.length() > 500 ? desc.substring(0, 500) : desc.toString();

        Set<String> tagSet = new LinkedHashSet<>();
        tagSet.add(condition);
        tagSet.add("校园二手");
        if (title.length() <= 20) {
            tagSet.add(title);
        }
        if (tagSet.size() < 5 && !keywords.isEmpty()) {
            String kw = keywords.split("[，,。；;\\s]+", 2)[0].trim();
            if (!kw.isEmpty() && kw.length() <= 20) {
                tagSet.add(kw);
            }
        }
        List<String> tags = new ArrayList<>(tagSet);
        if (tags.size() > 5) {
            tags = tags.subList(0, 5);
        }

        AiSuggestion suggestion = new AiSuggestion();
        suggestion.setDescription(description);
        suggestion.setTags(tags);
        suggestion.setDegraded(true);
        suggestion.setReason(reason);
        return suggestion;
    }
}
