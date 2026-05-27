package com.finance.agent.core.agent;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Agent 任务模型
 *
 * 用于描述一个需要 Agent 执行的子任务
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AgentTask {

    /**
     * 任务唯一标识
     */
    private String taskId;

    /**
     * 任务类型
     */
    private AgentType agentType;

    /**
     * 用户原始请求
     */
    private String userRequest;

    /**
     * 处理后的请求（可能被前序 Agent 处理过）
     */
    private String processedRequest;

    /**
     * 任务依赖的前置任务ID列表
     */
    private String[] dependsOn;

    /**
     * 执行模式：SEQUENTIAL（顺序）、PARALLEL（并行）
     */
    private ExecutionMode executionMode;

    /**
     * 任务优先级（数字越小优先级越高）
     */
    private int priority;

    /**
     * 任务元数据（如前序 Agent 的结果等）
     */
    private Map<String, Object> metadata;

    /**
     * 执行模式枚举
     */
    public enum ExecutionMode {
        /**
         * 顺序执行（等待前置任务完成）
         */
        SEQUENTIAL,

        /**
         * 并行执行（不等待前置任务）
         */
        PARALLEL
    }

    /**
     * 创建顺序任务
     */
    public static AgentTask sequential(AgentType agentType, String request) {
        return AgentTask.builder()
                .taskId(java.util.UUID.randomUUID().toString())
                .agentType(agentType)
                .userRequest(request)
                .processedRequest(request)
                .executionMode(ExecutionMode.SEQUENTIAL)
                .priority(0)
                .build();
    }

    /**
     * 创建并行任务
     */
    public static AgentTask parallel(AgentType agentType, String request) {
        return AgentTask.builder()
                .taskId(java.util.UUID.randomUUID().toString())
                .agentType(agentType)
                .userRequest(request)
                .processedRequest(request)
                .executionMode(ExecutionMode.PARALLEL)
                .priority(0)
                .build();
    }

    /**
     * 添加前置依赖
     */
    public AgentTask dependsOn(String... taskIds) {
        this.dependsOn = taskIds;
        return this;
    }

    /**
     * 设置优先级
     */
    public AgentTask priority(int priority) {
        this.priority = priority;
        return this;
    }

    /**
     * 添加元数据
     */
    public AgentTask metadata(String key, Object value) {
        if (this.metadata == null) {
            this.metadata = new java.util.HashMap<>();
        }
        this.metadata.put(key, value);
        return this;
    }
}
