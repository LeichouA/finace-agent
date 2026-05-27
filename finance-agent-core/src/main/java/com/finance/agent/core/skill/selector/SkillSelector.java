package com.finance.agent.core.skill.selector;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.skill.Skill;
import com.finance.agent.core.skill.registry.SkillRegistry;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 技能选择器
 *
 * 核心约束层：使用LLM分析用户意图，选择最合适的技能
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillSelector {

    private final ChatModel chatModel;
    private final SkillRegistry skillRegistry;
    private final ObjectMapper objectMapper;

    /**
     * 选择技能
     *
     * @param userInput 用户输入
     * @return 技能选择结果
     */
    public SkillSelectionResult select(String userInput) {
        log.info("[SkillSelector] 分析用户输入: {}", userInput);

        // 1. 构建选择Prompt
        String prompt = buildSelectionPrompt(userInput);

        // 2. 调用LLM
        String response = ChatClient.create(chatModel).prompt()
                .user(prompt)
                .call()
                .content();

        // 3. 解析结果
        SkillSelectionResult result = parseSelectionResult(response);

        // 4. 验证技能存在
        if (result.getSelectedSkillId() != null) {
            Skill skill = skillRegistry.getSkill(result.getSelectedSkillId());
            if (skill == null) {
                log.warn("[SkillSelector] LLM返回了不存在的技能ID: {}", result.getSelectedSkillId());
                result.setSelectedSkillId(null);
                result.setNeedsClarification(true);
                result.setClarificationQuestion("抱歉，我不确定如何处理您的请求，能否更详细地描述一下？");
            } else {
                result.setSelectedSkill(skill);
            }
        }

        log.info("[SkillSelector] 选择结果: skillId={}, confidence={}",
                result.getSelectedSkillId(), result.getConfidence());

        return result;
    }

    /**
     * 选择技能并提取参数
     */
    public SkillSelectionResult selectWithParams(String userInput) {
        SkillSelectionResult result = select(userInput);

        if (result.getSelectedSkill() != null) {
            // 提取参数
            Map<String, Object> params = extractParams(userInput, result.getSelectedSkill());
            result.setExtractedParams(params);
        }

        return result;
    }

    /**
     * 构建选择Prompt
     */
    private String buildSelectionPrompt(String userInput) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("你是一个技能选择器，负责分析用户意图并选择最合适的技能。\n\n");

        // 添加可用技能
        prompt.append(skillRegistry.getSkillSummary());
        prompt.append("\n");

        // 添加选择规则
        prompt.append("""
            ## 选择规则

            1. 仔细分析用户意图，选择最匹配的技能
            2. 如果用户意图不明确，设置 needsClarification=true 并提出澄清问题
            3. 如果没有匹配的技能，设置 selectedSkillId=null
            4. 提取用户输入中的参数信息

            ## 用户输入

            """);
        prompt.append(userInput);

        prompt.append("""

            ## 输出格式

            请输出严格的JSON格式（不要包含```json标记）：

            {
              "selectedSkillId": "技能ID或null",
              "confidence": 0.0到1.0的置信度,
              "reasoning": "选择理由",
              "needsClarification": true或false,
              "clarificationQuestion": "如果需要澄清，提出的问题",
              "extractedParams": {
                "参数名": "从用户输入提取的值"
              }
            }

            请输出选择结果：
            """);

        return prompt.toString();
    }

    /**
     * 解析选择结果
     */
    private SkillSelectionResult parseSelectionResult(String response) {
        try {
            String json = cleanJsonResponse(response);
            Map<String, Object> map = objectMapper.readValue(json, new TypeReference<>() {});

            SkillSelectionResult result = new SkillSelectionResult();
            result.setSelectedSkillId((String) map.get("selectedSkillId"));
            result.setConfidence(getDouble(map, "confidence", 0.0));
            result.setReasoning((String) map.get("reasoning"));
            result.setNeedsClarification(getBool(map, "needsClarification", false));
            result.setClarificationQuestion((String) map.get("clarificationQuestion"));

            @SuppressWarnings("unchecked")
            Map<String, Object> params = (Map<String, Object>) map.get("extractedParams");
            if (params != null) {
                result.setExtractedParams(params);
            }

            return result;

        } catch (Exception e) {
            log.error("[SkillSelector] 解析选择结果失败: {}", response, e);

            // 返回默认结果
            SkillSelectionResult result = new SkillSelectionResult();
            result.setNeedsClarification(true);
            result.setClarificationQuestion("抱歉，我无法理解您的请求，能否换一种方式描述？");
            return result;
        }
    }

    /**
     * 提取参数
     */
    private Map<String, Object> extractParams(String userInput, Skill skill) {
        StringBuilder prompt = new StringBuilder();

        prompt.append("从用户输入中提取技能参数。\n\n");
        prompt.append("## 技能信息\n");
        prompt.append("技能名称: ").append(skill.getName()).append("\n");
        prompt.append("技能描述: ").append(skill.getDescription()).append("\n\n");

        prompt.append("## 参数定义\n");
        if (skill.getInputParams() != null) {
            for (var param : skill.getInputParams()) {
                prompt.append("- ").append(param.getName());
                prompt.append(" (").append(param.getType()).append(")");
                if (param.isRequired()) {
                    prompt.append(" [必填]");
                }
                prompt.append(": ").append(param.getDescription()).append("\n");
            }
        }
        prompt.append("\n");

        prompt.append("## 用户输入\n");
        prompt.append(userInput).append("\n\n");

        prompt.append("## 输出格式\n");
        prompt.append("输出JSON格式的参数对象，例如：\n");
        prompt.append("{\"description\": \"用户描述\", \"period\": \"2024-03\"}\n");
        prompt.append("如果某个参数无法从用户输入中提取，不要包含该字段。\n\n");
        prompt.append("请输出参数：");

        try {
            String response = ChatClient.create(chatModel).prompt()
                    .user(prompt.toString())
                    .call()
                    .content();
            String json = cleanJsonResponse(response);

            @SuppressWarnings("unchecked")
            Map<String, Object> params = objectMapper.readValue(json, new TypeReference<>() {});
            return params != null ? params : new HashMap<>();

        } catch (Exception e) {
            log.error("[SkillSelector] 提取参数失败", e);
            return new HashMap<>();
        }
    }

    // ==================== 辅助方法 ====================

    private String cleanJsonResponse(String response) {
        String json = response.trim();
        if (json.startsWith("```json")) {
            json = json.substring(7);
        } else if (json.startsWith("```")) {
            json = json.substring(3);
        }
        if (json.endsWith("```")) {
            json = json.substring(0, json.length() - 3);
        }
        return json.trim();
    }

    private double getDouble(Map<String, Object> map, String key, double defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return defaultValue;
    }

    private boolean getBool(Map<String, Object> map, String key, boolean defaultValue) {
        Object value = map.get(key);
        if (value == null) return defaultValue;
        if (value instanceof Boolean) {
            return (Boolean) value;
        }
        return defaultValue;
    }
}
