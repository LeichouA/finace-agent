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

/**
 * 执行计划Action
 *
 * 执行任务计划，支持并行执行
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExecutePlanAction implements Action<WorkflowState, WorkflowEvent> {

    private final PlanningService planningService;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

        if (ctx == null || ctx.getExecutionPlan() == null) {
            log.error("[ExecutePlanAction] 执行计划为空");
            return;
        }

        ExecutionPlan plan = ctx.getExecutionPlan();
        log.info("[ExecutePlanAction] 开始执行计划: {}", plan.getPlanId());

        try {
            // 执行计划
            plan = planningService.executePlan(plan);

            // 更新上下文
            ctx.setExecutionPlan(plan);
            ctx.setCurrentStep("计划执行完成");

            // 判断执行结果
            if (plan.getStatus() == ExecutionPlan.PlanStatus.COMPLETED) {
                log.info("[ExecutePlanAction] 计划执行成功");
                context.getStateMachine().sendEvent(WorkflowEvent.PLAN_COMPLETED);
            } else if (plan.getStatus() == ExecutionPlan.PlanStatus.PARTIAL_SUCCESS) {
                log.info("[ExecutePlanAction] 计划部分成功");
                ctx.setNeedPlanAdjustment(true);
                context.getStateMachine().sendEvent(WorkflowEvent.PLAN_ADJUSTMENT_NEEDED);
            } else if (plan.getStatus() == ExecutionPlan.PlanStatus.FAILED) {
                log.warn("[ExecutePlanAction] 计划执行失败");
                // 检查是否可以调整计划
                if (canAdjustPlan(plan)) {
                    ctx.setNeedPlanAdjustment(true);
                    context.getStateMachine().sendEvent(WorkflowEvent.PLAN_ADJUSTMENT_NEEDED);
                } else {
                    context.getStateMachine().sendEvent(WorkflowEvent.ERROR);
                }
            }

        } catch (Exception e) {
            log.error("[ExecutePlanAction] 执行计划异常", e);
            ctx.setErrorMessage("执行计划异常: " + e.getMessage());
            context.getStateMachine().sendEvent(WorkflowEvent.ERROR);
        }
    }

    /**
     * 判断是否可以调整计划
     */
    private boolean canAdjustPlan(ExecutionPlan plan) {
        // 有失败的任务且可以重试或补偿
        return plan.getSubTasks().stream()
                .anyMatch(t -> t.getStatus() == SubTask.TaskStatus.FAILED
                        && (t.canRetry() || t.isSkippable()));
    }
}
