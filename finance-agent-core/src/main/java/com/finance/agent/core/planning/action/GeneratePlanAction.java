package com.finance.agent.core.planning.action;

import com.finance.agent.core.planning.model.ExecutionPlan;
import com.finance.agent.core.planning.model.SubTask;
import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 生成执行计划Action
 *
 * 分析任务依赖，生成执行顺序和并行策略
 */
@Slf4j
@Component
public class GeneratePlanAction implements Action<WorkflowState, WorkflowEvent> {

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

        if (ctx == null || ctx.getExecutionPlan() == null) {
            log.error("[GeneratePlanAction] 执行计划为空");
            return;
        }

        ExecutionPlan plan = ctx.getExecutionPlan();
        log.info("[GeneratePlanAction] 生成执行计划: {}", plan.getPlanId());

        try {
            // 计算并行层级
            calculateParallelLevels(plan);

            // 验证计划可执行性
            validatePlan(plan);

            // 设置初始上下文
            initializePlanContext(plan, ctx);

            log.info("[GeneratePlanAction] 执行计划生成完成，并行层级: {}",
                    (Object) plan.getContextValue("parallelLevels"));

            // 发送计划生成完成事件
            context.getStateMachine().sendEvent(WorkflowEvent.PLAN_GENERATED);

        } catch (Exception e) {
            log.error("[GeneratePlanAction] 生成执行计划失败", e);
            ctx.setErrorMessage("生成执行计划失败: " + e.getMessage());
            context.getStateMachine().sendEvent(WorkflowEvent.ERROR);
        }
    }

    /**
     * 计算并行层级
     */
    private void calculateParallelLevels(ExecutionPlan plan) {
        Map<Integer, java.util.List<SubTask>> levelMap = new java.util.HashMap<>();

        for (SubTask task : plan.getSubTasks()) {
            int level = calculateTaskLevel(plan, task.getTaskId());
            levelMap.computeIfAbsent(level, k -> new java.util.ArrayList<>()).add(task);
        }

        plan.setContextValue("parallelLevels", levelMap.size());
        plan.setContextValue("parallelGroups", levelMap);

        // 更新任务优先级
        int order = 1;
        for (int level = 0; level < levelMap.size(); level++) {
            for (SubTask task : levelMap.get(level)) {
                task.setPriority(order++);
            }
        }
    }

    /**
     * 计算任务层级
     */
    private int calculateTaskLevel(ExecutionPlan plan, String taskId) {
        java.util.List<String> deps = plan.getDependencies(taskId);
        if (deps.isEmpty()) {
            return 0;
        }

        int maxDepLevel = 0;
        for (String depId : deps) {
            maxDepLevel = Math.max(maxDepLevel, calculateTaskLevel(plan, depId));
        }

        return maxDepLevel + 1;
    }

    /**
     * 验证计划
     */
    private void validatePlan(ExecutionPlan plan) {
        // 检查是否有任务
        if (plan.getSubTasks().isEmpty()) {
            throw new RuntimeException("执行计划没有子任务");
        }

        // 检查是否有可执行的任务
        boolean hasExecutableTask = plan.getSubTasks().stream()
                .anyMatch(t -> t.getStatus() == SubTask.TaskStatus.PENDING);
        if (!hasExecutableTask) {
            throw new RuntimeException("没有可执行的任务");
        }
    }

    /**
     * 初始化计划上下文
     */
    private void initializePlanContext(ExecutionPlan plan, WorkflowContext ctx) {
        // 设置会计期间
        if (ctx.getPeriod() != null) {
            plan.setContextValue("period", ctx.getPeriod());
        }

        // 设置会话ID
        plan.setContextValue("sessionId", ctx.getSessionId());

        // 设置工作流ID
        plan.setContextValue("workflowId", ctx.getWorkflowId());
    }
}
