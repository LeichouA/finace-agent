package com.finance.agent.core.planning.action;

import com.finance.agent.core.planning.PlanningService;
import com.finance.agent.core.planning.model.ExecutionPlan;
import com.finance.agent.core.planning.model.SubTask;
import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 汇总结果Action
 *
 * 汇总所有子任务的执行结果，生成最终报告
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AggregateResultsAction implements Action<WorkflowState, WorkflowEvent> {

    private final PlanningService planningService;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

        if (ctx == null || ctx.getExecutionPlan() == null) {
            log.error("[AggregateResultsAction] 执行计划为空");
            return;
        }

        ExecutionPlan plan = ctx.getExecutionPlan();
        log.info("[AggregateResultsAction] 开始汇总结果: {}", plan.getPlanId());

        try {
            // 生成执行报告
            PlanningService.ExecutionReport report = planningService.getExecutionReport(plan);

            // 提取关键结果
            Map<String, Object> aggregatedResults = new HashMap<>();
            aggregatedResults.put("planId", plan.getPlanId());
            aggregatedResults.put("status", plan.getStatus().getLabel());
            aggregatedResults.put("progress", report.getProgress());
            aggregatedResults.put("totalTasks", report.getTotalTasks());
            aggregatedResults.put("successTasks", report.getSuccessTasks());
            aggregatedResults.put("failedTasks", report.getFailedTasks());
            aggregatedResults.put("totalDurationMs", report.getTotalDurationMs());
            aggregatedResults.put("adjustmentCount", report.getAdjustmentCount());

            // 收集成功的任务输出
            Map<String, Object> taskOutputs = collectTaskOutputs(plan);
            aggregatedResults.put("taskOutputs", taskOutputs);

            // 收集错误信息
            if (!report.getErrors().isEmpty()) {
                aggregatedResults.put("errors", report.getErrors());
            }

            // 生成摘要
            String summary = generateSummary(plan, report);
            aggregatedResults.put("summary", summary);

            // 保存到上下文
            ctx.addExtendedData("executionReport", aggregatedResults);
            ctx.addExtendedData("executionSummary", summary);

            log.info("[AggregateResultsAction] 结果汇总完成: {}", summary);

            // 发送汇总完成事件
            context.getStateMachine().sendEvent(WorkflowEvent.RESULTS_AGGREGATED);

        } catch (Exception e) {
            log.error("[AggregateResultsAction] 汇总结果异常", e);
            ctx.setErrorMessage("汇总结果异常: " + e.getMessage());
            context.getStateMachine().sendEvent(WorkflowEvent.ERROR);
        }
    }

    /**
     * 收集任务输出
     */
    private Map<String, Object> collectTaskOutputs(ExecutionPlan plan) {
        Map<String, Object> outputs = new HashMap<>();

        for (SubTask task : plan.getSubTasks()) {
            if (task.getStatus() == SubTask.TaskStatus.SUCCESS
                    && task.getResult() != null
                    && task.getResult().getOutput() != null) {

                String key = task.getName().replaceAll("\\s+", "_");
                outputs.put(key, task.getResult().getOutput());
            }
        }

        return outputs;
    }

    /**
     * 生成执行摘要
     */
    private String generateSummary(ExecutionPlan plan, PlanningService.ExecutionReport report) {
        StringBuilder summary = new StringBuilder();

        summary.append("执行计划: ").append(plan.getName()).append("\n");
        summary.append("状态: ").append(plan.getStatus().getLabel()).append("\n");
        summary.append("进度: ").append(String.format("%.1f%%", report.getProgress())).append("\n");
        summary.append("任务统计: 共").append(report.getTotalTasks())
                .append("个任务，成功").append(report.getSuccessTasks())
                .append("个，失败").append(report.getFailedTasks())
                .append("个，跳过").append(report.getSkippedTasks()).append("个\n");

        if (report.getTotalDurationMs() > 0) {
            summary.append("总耗时: ").append(formatDuration(report.getTotalDurationMs())).append("\n");
        }

        if (report.getAdjustmentCount() > 0) {
            summary.append("计划调整次数: ").append(report.getAdjustmentCount()).append("\n");
        }

        // 添加失败任务信息
        List<SubTask> failedTasks = plan.getSubTasks().stream()
                .filter(t -> t.getStatus() == SubTask.TaskStatus.FAILED)
                .collect(Collectors.toList());

        if (!failedTasks.isEmpty()) {
            summary.append("\n失败任务:\n");
            for (SubTask task : failedTasks) {
                summary.append("- ").append(task.getName()).append(": ");
                if (task.getResult() != null) {
                    summary.append(task.getResult().getErrorMessage());
                }
                summary.append("\n");
            }
        }

        return summary.toString();
    }

    /**
     * 格式化持续时间
     */
    private String formatDuration(long ms) {
        if (ms < 1000) {
            return ms + "ms";
        } else if (ms < 60000) {
            return String.format("%.2fs", ms / 1000.0);
        } else {
            long minutes = ms / 60000;
            long seconds = (ms % 60000) / 1000;
            return String.format("%dm %ds", minutes, seconds);
        }
    }
}
