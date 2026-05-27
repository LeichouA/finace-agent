package com.finance.agent.core.skill.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 技能执行结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SkillResult {

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 输出数据
     */
    private Object output;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 错误代码
     */
    private String errorCode;

    /**
     * 执行耗时（毫秒）
     */
    private long durationMs;

    /**
     * 完成时间
     */
    private LocalDateTime completionTime;

    /**
     * 需要用户澄清的问题
     */
    private java.util.List<String> clarificationQuestions;

    /**
     * 后续建议
     */
    private java.util.List<String> suggestions;

    /**
     * 调试信息
     */
    private String debugInfo;

    // ==================== 静态工厂方法 ====================

    public static SkillResult success(Object output) {
        return SkillResult.builder()
                .success(true)
                .output(output)
                .completionTime(LocalDateTime.now())
                .build();
    }

    public static SkillResult success(Object output, java.util.List<String> suggestions) {
        return SkillResult.builder()
                .success(true)
                .output(output)
                .suggestions(suggestions)
                .completionTime(LocalDateTime.now())
                .build();
    }

    public static SkillResult failure(String errorMessage) {
        return SkillResult.builder()
                .success(false)
                .errorMessage(errorMessage)
                .completionTime(LocalDateTime.now())
                .build();
    }

    public static SkillResult failure(String errorCode, String errorMessage) {
        return SkillResult.builder()
                .success(false)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .completionTime(LocalDateTime.now())
                .build();
    }

    public static SkillResult needClarification(java.util.List<String> questions) {
        return SkillResult.builder()
                .success(false)
                .errorCode("CLARIFICATION_NEEDED")
                .clarificationQuestions(questions)
                .completionTime(LocalDateTime.now())
                .build();
    }

    /**
     * 是否需要用户澄清
     */
    public boolean needsClarification() {
        return "CLARIFICATION_NEEDED".equals(errorCode);
    }
}
