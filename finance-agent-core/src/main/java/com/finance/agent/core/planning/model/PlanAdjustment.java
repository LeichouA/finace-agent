package com.finance.agent.core.planning.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 计划调整记录
 *
 * 记录计划执行过程中的调整历史
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PlanAdjustment implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 调整ID
     */
    private String adjustmentId;

    /**
     * 调整时间
     */
    private LocalDateTime adjustmentTime;

    /**
     * 触发调整的原因
     */
    private AdjustmentTrigger trigger;

    /**
     * 调整类型
     */
    private AdjustmentType type;

    /**
     * 触发调整的任务ID
     */
    private String triggerTaskId;

    /**
     * 触发调整的任务结果
     */
    private TaskResult triggerTaskResult;

    /**
     * 调整描述
     */
    private String description;

    /**
     * 新增的任务
     */
    @Builder.Default
    private List<SubTask> addedTasks = new ArrayList<>();

    /**
     * 移除的任务ID
     */
    @Builder.Default
    private List<String> removedTaskIds = new ArrayList<>();

    /**
     * 修改的任务
     */
    @Builder.Default
    private List<SubTask> modifiedTasks = new ArrayList<>();

    /**
     * 新增的依赖关系
     */
    @Builder.Default
    private List<DependencyChange> addedDependencies = new ArrayList<>();

    /**
     * 移除的依赖关系
     */
    @Builder.Default
    private List<DependencyChange> removedDependencies = new ArrayList<>();

    /**
     * 调整前的计划版本
     */
    private int previousVersion;

    /**
     * 调整后的计划版本
     */
    private int newVersion;

    /**
     * 调整触发原因枚举
     */
    public enum AdjustmentTrigger {
        /**
         * 任务执行失败
         */
        TASK_FAILED("任务执行失败"),

        /**
         * 任务执行超时
         */
        TASK_TIMEOUT("任务执行超时"),

        /**
         * 依赖任务失败
         */
        DEPENDENCY_FAILED("依赖任务失败"),

        /**
         * 条件分支判断
         */
        CONDITION_EVALUATION("条件分支判断"),

        /**
         * 循环迭代
         */
        LOOP_ITERATION("循环迭代"),

        /**
         * 用户干预
         */
        USER_INTERVENTION("用户干预"),

        /**
         * 资源限制
         */
        RESOURCE_CONSTRAINT("资源限制"),

        /**
         * 错误恢复
         */
        ERROR_RECOVERY("错误恢复"),

        /**
         * 优化建议
         */
        OPTIMIZATION("优化建议");

        private final String label;

        AdjustmentTrigger(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 调整类型枚举
     */
    public enum AdjustmentType {
        /**
         * 添加任务
         */
        ADD_TASK("添加任务"),

        /**
         * 移除任务
         */
        REMOVE_TASK("移除任务"),

        /**
         * 修改任务
         */
        MODIFY_TASK("修改任务"),

        /**
         * 添加依赖
         */
        ADD_DEPENDENCY("添加依赖"),

        /**
         * 移除依赖
         */
        REMOVE_DEPENDENCY("移除依赖"),

        /**
         * 重试任务
         */
        RETRY_TASK("重试任务"),

        /**
         * 跳过任务
         */
        SKIP_TASK("跳过任务"),

        /**
         * 替换执行器
         */
        REPLACE_EXECUTOR("替换执行器"),

        /**
         * 补偿任务
         */
        COMPENSATION("补偿任务"),

        /**
         * 计划重组
         */
        REPLAN("计划重组");

        private final String label;

        AdjustmentType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 依赖变更记录
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DependencyChange implements Serializable {
        private String taskId;
        private String dependsOnTaskId;

        public static DependencyChange of(String taskId, String dependsOnTaskId) {
            return DependencyChange.builder()
                    .taskId(taskId)
                    .dependsOnTaskId(dependsOnTaskId)
                    .build();
        }
    }

    /**
     * 创建任务失败触发的调整
     */
    public static PlanAdjustment forTaskFailure(String taskId, TaskResult result) {
        return PlanAdjustment.builder()
                .adjustmentId("ADJ-" + System.currentTimeMillis())
                .adjustmentTime(LocalDateTime.now())
                .trigger(AdjustmentTrigger.TASK_FAILED)
                .triggerTaskId(taskId)
                .triggerTaskResult(result)
                .build();
    }

    /**
     * 添加新增任务记录
     */
    public void addAddedTask(SubTask task) {
        if (addedTasks == null) {
            addedTasks = new ArrayList<>();
        }
        addedTasks.add(task);
    }

    /**
     * 添加移除任务记录
     */
    public void addRemovedTaskId(String taskId) {
        if (removedTaskIds == null) {
            removedTaskIds = new ArrayList<>();
        }
        removedTaskIds.add(taskId);
    }

    /**
     * 获取调整摘要
     */
    public String getSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("调整原因: ").append(trigger.getLabel()).append("\n");
        sb.append("调整类型: ").append(type.getLabel()).append("\n");
        sb.append("调整描述: ").append(description).append("\n");

        if (!addedTasks.isEmpty()) {
            sb.append("新增任务: ").append(addedTasks.size()).append("个\n");
        }
        if (!removedTaskIds.isEmpty()) {
            sb.append("移除任务: ").append(removedTaskIds.size()).append("个\n");
        }
        if (!modifiedTasks.isEmpty()) {
            sb.append("修改任务: ").append(modifiedTasks.size()).append("个\n");
        }

        return sb.toString();
    }
}
