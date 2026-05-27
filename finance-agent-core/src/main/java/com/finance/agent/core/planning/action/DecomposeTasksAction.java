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
 * 任务分解Action
 *
 * 将复杂用户请求分解为子任务
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DecomposeTasksAction implements Action<WorkflowState, WorkflowEvent> {

    private final PlanningService planningService;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

        if (ctx == null) {
            log.error("[DecomposeTasksAction] 工作流上下文为空");
            return;
        }

        log.info("[DecomposeTasksAction] 开始分解任务: {}", ctx.getUserInput());

        try {
            // 使用PlanningService进行任务分解
            ExecutionPlan plan = planningService.planOnly(ctx.getUserInput());

            // 保存到工作流上下文
            ctx.setExecutionPlan(plan);
            ctx.setPlanningEnabled(true);

            log.info("[DecomposeTasksAction] 任务分解完成，共{}个子任务", plan.getSubTasks().size());

            // 发送任务分解完成事件
            context.getStateMachine().sendEvent(WorkflowEvent.TASKS_DECOMPOSED);

        } catch (Exception e) {
            log.error("[DecomposeTasksAction] 任务分解失败", e);
            ctx.setErrorMessage("任务分解失败: " + e.getMessage());
            context.getStateMachine().sendEvent(WorkflowEvent.DECOMPOSITION_FAILED);
        }
    }
}
