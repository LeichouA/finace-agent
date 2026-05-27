package com.finance.agent.core.workflow.action;

import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;

import java.time.LocalDateTime;

/**
 * 工作流动作基类
 *
 * 提供通用的上下文操作方法
 */
@Slf4j
public abstract class BaseWorkflowAction implements Action<WorkflowState, WorkflowEvent> {

    /**
     * 从状态上下文中获取工作流上下文
     */
    protected WorkflowContext getWorkflowContext(StateContext<WorkflowState, WorkflowEvent> context) {
        return context.getExtendedState().get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);
    }

    /**
     * 保存工作流上下文到扩展状态
     */
    protected void saveWorkflowContext(StateContext<WorkflowState, WorkflowEvent> context, WorkflowContext workflowContext) {
        workflowContext.setUpdateTime(LocalDateTime.now());
        context.getExtendedState().getVariables().put(WorkflowContext.class.getSimpleName(), workflowContext);
    }

    /**
     * 发送事件到状态机
     */
    protected void sendEvent(StateContext<WorkflowState, WorkflowEvent> context, WorkflowEvent event) {
        context.getStateMachine().sendEvent(MessageBuilder.withPayload(event).build());
    }

    /**
     * 记录错误
     */
    protected void recordError(WorkflowContext ctx, String errorMessage, Exception e) {
        ctx.setErrorMessage(errorMessage);
        if (e != null) {
            ctx.setErrorStack(getStackTrace(e));
        }
        log.error("工作流执行错误: workflowId={}, error={}", ctx.getWorkflowId(), errorMessage, e);
    }

    /**
     * 获取堆栈信息
     */
    private String getStackTrace(Exception e) {
        StringBuilder sb = new StringBuilder();
        for (StackTraceElement element : e.getStackTrace()) {
            sb.append(element.toString()).append("\n");
            if (sb.length() > 2000) {
                sb.append("...");
                break;
            }
        }
        return sb.toString();
    }

    /**
     * 更新执行进度
     */
    protected void updateProgress(WorkflowContext ctx, String stepName) {
        ctx.setCurrentStep(stepName);
        ctx.setExecutedSteps(ctx.getExecutedSteps() + 1);
        log.info("工作流进度: workflowId={}, step={}, executedSteps={}",
            ctx.getWorkflowId(), stepName, ctx.getExecutedSteps());
    }
}
