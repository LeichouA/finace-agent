package com.finance.agent.core.planning.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 执行计划
 *
 * 表示一个完整的任务执行计划，包含多个子任务及其依赖关系
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutionPlan implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 计划ID
     */
    private String planId;

    /**
     * 计划名称
     */
    private String name;

    /**
     * 原始用户请求
     */
    private String originalRequest;

    /**
     * 计划状态
     */
    private PlanStatus status;

    /**
     * 所有子任务
     */
    @Builder.Default
    private List<SubTask> subTasks = new ArrayList<>();

    /**
     * 任务依赖图（邻接表：taskId -> 依赖的taskId列表）
     */
    @Builder.Default
    private Map<String, List<String>> dependencies = new HashMap<>();

    /**
     * 执行上下文（任务间共享数据）
     */
    @Builder.Default
    private Map<String, Object> context = new HashMap<>();

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 开始执行时间
     */
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 计划版本号（用于计划调整时版本控制）
     */
    @Builder.Default
    private int version = 1;

    /**
     * 调整历史
     */
    @Builder.Default
    private List<PlanAdjustment> adjustmentHistory = new ArrayList<>();

    /**
     * 计划状态枚举
     */
    public enum PlanStatus {
        /**
         * 已创建，等待执行
         */
        CREATED("已创建"),

        /**
         * 执行中
         */
        RUNNING("执行中"),

        /**
         * 部分成功
         */
        PARTIAL_SUCCESS("部分成功"),

        /**
         * 已完成
         */
        COMPLETED("已完成"),

        /**
         * 已失败
         */
        FAILED("已失败"),

        /**
         * 已取消
         */
        CANCELLED("已取消"),

        /**
         * 调整中
         */
        ADJUSTING("调整中");

        private final String label;

        PlanStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        public boolean isTerminal() {
            return this == COMPLETED || this == FAILED || this == CANCELLED;
        }
    }

    /**
     * 添加子任务
     */
    public void addSubTask(SubTask subTask) {
        if (subTasks == null) {
            subTasks = new ArrayList<>();
        }
        subTasks.add(subTask);
    }

    /**
     * 添加依赖关系
     */
    public void addDependency(String taskId, String dependsOnTaskId) {
        dependencies.computeIfAbsent(taskId, k -> new ArrayList<>()).add(dependsOnTaskId);
    }

    /**
     * 获取指定任务的依赖任务
     */
    public List<String> getDependencies(String taskId) {
        return dependencies.getOrDefault(taskId, new ArrayList<>());
    }

    /**
     * 获取指定ID的子任务
     */
    public SubTask getSubTask(String taskId) {
        return subTasks.stream()
                .filter(t -> t.getTaskId().equals(taskId))
                .findFirst()
                .orElse(null);
    }

    /**
     * 获取所有可执行的任务（依赖已满足）
     */
    public List<SubTask> getExecutableTasks() {
        return subTasks.stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.PENDING)
                .filter(t -> areDependenciesMet(t.getTaskId()))
                .toList();
    }

    /**
     * 检查任务的依赖是否都已满足
     */
    public boolean areDependenciesMet(String taskId) {
        List<String> deps = getDependencies(taskId);
        return deps.stream().allMatch(depId -> {
            SubTask depTask = getSubTask(depId);
            return depTask != null && depTask.getStatus() == SubTask.TaskStatus.SUCCESS;
        });
    }

    /**
     * 获取执行进度
     */
    public double getProgress() {
        if (subTasks == null || subTasks.isEmpty()) {
            return 0.0;
        }
        long completed = subTasks.stream()
                .filter(t -> t.getStatus().isTerminal())
                .count();
        return (double) completed / subTasks.size() * 100;
    }

    /**
     * 获取执行摘要
     */
    public String getSummary() {
        int total = subTasks.size();
        long success = subTasks.stream().filter(t -> t.getStatus() == SubTask.TaskStatus.SUCCESS).count();
        long failed = subTasks.stream().filter(t -> t.getStatus() == SubTask.TaskStatus.FAILED).count();
        long pending = subTasks.stream().filter(t -> t.getStatus() == SubTask.TaskStatus.PENDING).count();
        long running = subTasks.stream().filter(t -> t.getStatus() == SubTask.TaskStatus.RUNNING).count();

        return String.format("总任务: %d, 成功: %d, 失败: %d, 执行中: %d, 待执行: %d, 进度: %.1f%%",
                total, success, failed, running, pending, getProgress());
    }

    /**
     * 设置上下文数据
     */
    public void setContextValue(String key, Object value) {
        if (context == null) {
            context = new HashMap<>();
        }
        context.put(key, value);
    }

    /**
     * 获取上下文数据
     */
    @SuppressWarnings("unchecked")
    public <T> T getContextValue(String key) {
        if (context == null) {
            return null;
        }
        return (T) context.get(key);
    }
}
