package com.finance.agent.core.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Agent 任务执行结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskResult {

    /**
     * 任务ID
     */
    private String taskId;

    /**
     * 对应的 Agent 类型
     */
    private AgentType agentType;

    /**
     * 执行状态
     */
    private Status status;

    /**
     * 执行结果内容
     */
    private String content;

    /**
     * 错误信息（如果失败）
     */
    private String errorMessage;

    /**
     * 执行耗时（毫秒）
     */
    private long elapsedMs;

    /**
     * 开始时间
     */
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 结果元数据（如提取的关键信息供后续 Agent 使用）
     */
    private Map<String, Object> extractedData;

    /**
     * 执行状态枚举
     */
    public enum Status {
        /**
         * 待执行
         */
        PENDING,

        /**
         * 执行中
         */
        RUNNING,

        /**
         * 执行成功
         */
        SUCCESS,

        /**
         * 执行失败
         */
        FAILED,

        /**
         * 已取消
         */
        CANCELLED
    }

    /**
     * 创建成功结果
     */
    public static TaskResult success(String taskId, AgentType agentType, String content, long elapsedMs) {
        return TaskResult.builder()
                .taskId(taskId)
                .agentType(agentType)
                .status(Status.SUCCESS)
                .content(content)
                .elapsedMs(elapsedMs)
                .startTime(LocalDateTime.now().minusNanos(elapsedMs * 1_000_000))
                .endTime(LocalDateTime.now())
                .build();
    }

    /**
     * 创建失败结果
     */
    public static TaskResult failure(String taskId, AgentType agentType, String errorMessage, long elapsedMs) {
        return TaskResult.builder()
                .taskId(taskId)
                .agentType(agentType)
                .status(Status.FAILED)
                .errorMessage(errorMessage)
                .elapsedMs(elapsedMs)
                .startTime(LocalDateTime.now().minusNanos(elapsedMs * 1_000_000))
                .endTime(LocalDateTime.now())
                .build();
    }

    /**
     * 是否成功
     */
    public boolean isSuccess() {
        return status == Status.SUCCESS;
    }

    /**
     * 获取执行时间描述
     */
    public String getElapsedTimeDesc() {
        if (elapsedMs < 1000) {
            return elapsedMs + "ms";
        } else {
            return String.format("%.2fs", elapsedMs / 1000.0);
        }
    }
}
