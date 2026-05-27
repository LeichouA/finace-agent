package com.finance.agent.core.skill;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 技能输出定义
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillOutput {

    /**
     * 输出类型
     */
    private String type;

    /**
     * 输出描述
     */
    private String description;

    /**
     * 输出JSON Schema（用于结构化输出）
     */
    private String jsonSchema;

    /**
     * 输出示例
     */
    private Object example;

    // ==================== 静态工厂方法 ====================

    public static SkillOutput of(String type, String description) {
        return SkillOutput.builder()
                .type(type)
                .description(description)
                .build();
    }

    public static SkillOutput withSchema(String description, String jsonSchema) {
        return SkillOutput.builder()
                .type("object")
                .description(description)
                .jsonSchema(jsonSchema)
                .build();
    }
}
