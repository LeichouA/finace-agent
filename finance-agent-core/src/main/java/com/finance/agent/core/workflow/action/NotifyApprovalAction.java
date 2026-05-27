package com.finance.agent.core.workflow.action;

import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

/**
 * 通知审批动作
 *
 * 当凭证金额超过阈值时，发送审批通知
 */
@Slf4j
@Component
public class NotifyApprovalAction extends BaseWorkflowAction {

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        log.info("发送审批通知: workflowId={}, amount={}", ctx.getWorkflowId(), ctx.getAmount());

        try {
            // TODO: 实际发送审批通知
            // 可以通过以下方式：
            // 1. 发送邮件通知财务主管
            // 2. 发送企业微信/钉钉消息
            // 3. 写入审批任务表

            log.info("=== 审批通知 ===");
            log.info("工作流ID: {}", ctx.getWorkflowId());
            log.info("凭证金额: {} 元", ctx.getAmount());
            log.info("摘要: {}", ctx.getSummary());
            log.info("模板: {}", ctx.getTemplateName());
            log.info("等待审批人确认...");

            // 这里只是记录日志，实际需要等待外部审批信号
            // 审批通过后会通过 WorkflowService.sendApproval() 发送 APPROVE 事件

        } catch (Exception e) {
            log.error("发送审批通知失败", e);
        }
    }
}
