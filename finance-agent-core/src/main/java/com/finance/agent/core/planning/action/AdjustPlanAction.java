package com.finance.agent.core.planning.action;

import com.finance.agent.core.planning.PlanningService;
import com.finance.agent.core.planning.model.ExecutionPlan;
import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;

/**
 * 调整计划Action
 *
 * 根据执行结果动态调整计划
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdjustPlanAction implements Action<WorkflowState, WorkflowEvent> {

    private final PlanningService planningService;

    /**
     * 最大调整次数
     */
    private static final int MAX_ADJUSTMENTS = 5;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

        if (ctx == null || ctx.getExecutionPlan() == null) {
            log.error("[AdjustPlanAction] 执行计划为空");
            return;
        }

        ExecutionPlan plan = ctx.getExecutionPlan();
        log.info("[AdjustPlanAction] 开始调整计划: {}, 当前版本: {}", plan.getPlanId(), plan.getVersion());

        try {
            // 检查调整次数
            if (plan.getAdjustmentHistory().size() >= MAX_ADJUSTMENTS) {
                log.warn("[AdjustPlanAction] 已达到最大调整次数");
                ctx.setErrorMessage("已达到最大调整次数，无法继续调整");
                context.getStateMachine().sendEvent(WorkflowEvent.ERROR);
                return;
            }

            // 调整计划
            boolean adjusted = planningService.adjustPlan(plan);

            if (adjusted) {
                log.info("[AdjustPlanAction] 计划已调整，新版本: {}", plan.getVersion());
                ctx.setExecutionPlan(plan);

                // 继续执行调整后的计划
                context.getStateMachine().sendEvent(WorkflowEvent.PLAN_ADJUSTED);
            } else {
                log.info("[AdjustPlanAction] 无需调整计划");
                // 无法调整，直接汇总结果
                context.getStateMachine().sendEvent(WorkflowEvent.RESULTS_AGGREGATED);
            }

        } catch (Exception e) {
            log.error("[AdjustPlanAction] 调整计划异常", e);
            ctx.setErrorMessage("调整计划异常: " + e.getMessage());
            context.getStateMachine().sendEvent(WorkflowEvent.ERROR);
        }
    }
}
