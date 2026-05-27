package com.finance.agent.core.planning.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 任务执行结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResult implements Serializable {

    private static final long serialVersionUID = 1L;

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
     * 错误堆栈
     */
    private String errorStack;

    /**
     * 错误类型
     */
    private ErrorType errorType;

    /**
     * 执行耗时（毫秒）
     */
    private long durationMs;

    /**
     * Token消耗
     */
    private TokenUsage tokenUsage;

    /**
     * 工具调用记录
     */
    @Builder.Default
    private Map<String, Object> toolCalls = new HashMap<>();

    /**
     * 扩展元数据
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    /**
     * 完成时间
     */
    private LocalDateTime completionTime;

    /**
     * 错误类型枚举
     */
    public enum ErrorType {
        /**
         * 参数错误
         */
        INVALID_INPUT("参数错误"),

        /**
         * 工具调用失败
         */
        TOOL_ERROR("工具调用失败"),

        /**
         * Agent执行失败
         */
        AGENT_ERROR("Agent执行失败"),

        /**
         * 超时
         */
        TIMEOUT("执行超时"),

        /**
         * 依赖任务失败
         */
        DEPENDENCY_FAILED("依赖任务失败"),

        /**
         * 资源不可用
         */
        RESOURCE_UNAVAILABLE("资源不可用"),

        /**
         * 业务规则校验失败
         */
        BUSINESS_RULE_VIOLATION("业务规则校验失败"),

        /**
         * 未知错误
         */
        UNKNOWN("未知错误");

        private final String label;

        ErrorType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * Token使用量
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TokenUsage implements Serializable {
        private long promptTokens;
        private long completionTokens;
        private long totalTokens;

        public static TokenUsage of(long prompt, long completion) {
            return TokenUsage.builder()
                    .promptTokens(prompt)
                    .completionTokens(completion)
                    .totalTokens(prompt + completion)
                    .build();
        }
    }

    /**
     * 创建成功结果
     */
    public static TaskResult success(Object output) {
        return TaskResult.builder()
                .success(true)
                .output(output)
                .completionTime(LocalDateTime.now())
                .build();
    }

    /**
     * 创建失败结果
     */
    public static TaskResult failure(String errorMessage) {
        return TaskResult.builder()
                .success(false)
                .errorMessage(errorMessage)
                .completionTime(LocalDateTime.now())
                .build();
    }

    /**
     * 创建失败结果（带异常）
     */
    public static TaskResult failure(String errorMessage, Throwable error) {
        TaskResult result = failure(errorMessage);
        if (error != null) {
            result.setErrorStack(getStackTraceString(error));
        }
        return result;
    }

    /**
     * 创建失败结果（带类型）
     */
    public static TaskResult failure(String errorMessage, ErrorType errorType) {
        TaskResult result = failure(errorMessage);
        result.setErrorType(errorType);
        return result;
    }

    private static String getStackTraceString(Throwable t) {
        StringBuilder sb = new StringBuilder();
        sb.append(t.toString()).append("\n");
        for (StackTraceElement e : t.getStackTrace()) {
            sb.append("\tat ").append(e.toString()).append("\n");
        }
        return sb.toString();
    }
}
