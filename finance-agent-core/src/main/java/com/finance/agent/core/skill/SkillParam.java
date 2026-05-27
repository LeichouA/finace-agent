package com.finance.agent.core.skill;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 技能参数定义
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillParam {

    /**
     * 参数名称
     */
    private String name;

    /**
     * 参数类型
     */
    private String type;

    /**
     * 参数描述
     */
    private String description;

    /**
     * 是否必填
     */
    @Builder.Default
    private boolean required = true;

    /**
     * 默认值
     */
    private Object defaultValue;

    /**
     * 参数校验规则（正则表达式或校验函数名）
     */
    private String validationRule;

    /**
     * 参数示例值
     */
    private Object example;

    /**
     * 枚举值列表（如果是枚举类型）
     */
    private java.util.List<String> enumValues;

    // ==================== 静态工厂方法 ====================

    public static SkillParam required(String name, String type, String description) {
        return SkillParam.builder()
                .name(name)
                .type(type)
                .description(description)
                .required(true)
                .build();
    }

    public static SkillParam optional(String name, String type, String description) {
        return SkillParam.builder()
                .name(name)
                .type(type)
                .description(description)
                .required(false)
                .build();
    }

    public static SkillParam withEnum(String name, String description, java.util.List<String> enumValues) {
        return SkillParam.builder()
                .name(name)
                .type("enum")
                .description(description)
                .required(true)
                .enumValues(enumValues)
                .build();
    }
}
