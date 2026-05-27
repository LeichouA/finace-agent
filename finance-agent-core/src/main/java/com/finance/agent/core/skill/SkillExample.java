package com.finance.agent.core.skill;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 技能执行示例
 *
 * 用于Few-shot学习，帮助LLM理解如何使用该技能
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillExample {

    /**
     * 示例描述
     */
    private String description;

    /**
     * 用户输入
     */
    private String userInput;

    /**
     * 提取的参数
     */
    private Map<String, Object> extractedParams;

    /**
     * 执行结果
     */
    private Object result;

    /**
     * 结果说明
     */
    private String resultExplanation;

    // ==================== 静态工厂方法 ====================

    public static SkillExample of(String userInput, Map<String, Object> params, Object result) {
        return SkillExample.builder()
                .userInput(userInput)
                .extractedParams(params)
                .result(result)
                .build();
    }

    public static SkillExample withExplanation(String userInput, Map<String, Object> params,
                                                Object result, String explanation) {
        return SkillExample.builder()
                .userInput(userInput)
                .extractedParams(params)
                .result(result)
                .resultExplanation(explanation)
                .build();
    }
}
