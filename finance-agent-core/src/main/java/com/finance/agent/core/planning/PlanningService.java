package com.finance.agent.core.planning;

import com.finance.agent.core.planning.model.ExecutionPlan;
import com.finance.agent.core.planning.model.SubTask;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 任务规划服务
 *
 * 整合TaskPlanner、PlanExecutor、PlanAdjuster，提供统一的任务规划与执行入口
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlanningService {

    private final TaskPlanner taskPlanner;
    private final PlanExecutor planExecutor;
    private final PlanAdjuster planAdjuster;

    /**
     * 规划并执行任务
     *
     * @param userRequest 用户请求
     * @return 执行计划（包含执行结果）
     */
    public ExecutionPlan planAndExecute(String userRequest) {
        log.info("[PlanningService] 开始规划并执行任务: {}", userRequest);

        // 1. 任务分解
        ExecutionPlan plan = taskPlanner.plan(userRequest);

        // 2. 执行计划
        plan = planExecutor.execute(plan);

        // 3. 返回结果
        log.info("[PlanningService] 任务执行完成: {}, 状态: {}", plan.getPlanId(), plan.getStatus());
        return plan;
    }

    /**
     * 仅规划任务（不执行）
     */
    public ExecutionPlan planOnly(String userRequest) {
        log.info("[PlanningService] 仅规划任务: {}", userRequest);
        return taskPlanner.plan(userRequest);
    }

    /**
     * 执行已有计划
     */
    public ExecutionPlan executePlan(ExecutionPlan plan) {
        log.info("[PlanningService] 执行已有计划: {}", plan.getPlanId());
        return planExecutor.execute(plan);
    }

    /**
     * 调整计划
     */
    public boolean adjustPlan(ExecutionPlan plan) {
        log.info("[PlanningService] 调整计划: {}", plan.getPlanId());
        return planAdjuster.adjust(plan);
    }

    /**
     * 取消计划执行
     */
    public void cancelPlan(ExecutionPlan plan) {
        log.info("[PlanningService] 取消计划: {}", plan.getPlanId());
        planExecutor.cancel(plan);
    }

    /**
     * 获取执行报告
     */
    public ExecutionReport getExecutionReport(ExecutionPlan plan) {
        ExecutionReport report = new ExecutionReport();
        report.setPlanId(plan.getPlanId());
        report.setPlanName(plan.getName());
        report.setOriginalRequest(plan.getOriginalRequest());
        report.setStatus(plan.getStatus().getLabel());
        report.setProgress(plan.getProgress());
        report.setSummary(plan.getSummary());
        report.setVersion(plan.getVersion());

        // 统计任务执行情况
        int total = plan.getSubTasks().size();
        long success = plan.getSubTasks().stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.SUCCESS)
                .count();
        long failed = plan.getSubTasks().stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.FAILED)
                .count();
        long skipped = plan.getSubTasks().stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.SKIPPED)
                .count();

        report.setTotalTasks(total);
        report.setSuccessTasks((int) success);
        report.setFailedTasks((int) failed);
        report.setSkippedTasks((int) skipped);

        // 计算总耗时
        long totalDurationMs = plan.getSubTasks().stream()
                .mapToLong(t -> t.getDuration() != null ? t.getDuration().toMillis() : 0)
                .sum();
        report.setTotalDurationMs(totalDurationMs);

        // 收集错误信息
        for (SubTask task : plan.getSubTasks()) {
            if (task.getStatus() == SubTask.TaskStatus.FAILED && task.getResult() != null) {
                report.addError(task.getTaskId(), task.getName(), task.getResult().getErrorMessage());
            }
        }

        // 收集调整历史
        report.setAdjustmentCount(plan.getAdjustmentHistory().size());

        return report;
    }

    /**
     * 执行报告
     */
    @lombok.Data
    public static class ExecutionReport {
        private String planId;
        private String planName;
        private String originalRequest;
        private String status;
        private double progress;
        private String summary;
        private int version;

        private int totalTasks;
        private int successTasks;
        private int failedTasks;
        private int skippedTasks;
        private long totalDurationMs;
        private int adjustmentCount;

        private Map<String, String> errors = new HashMap<>();

        public void addError(String taskId, String taskName, String errorMessage) {
            errors.put(taskId + "_" + taskName, errorMessage);
        }
    }
}
