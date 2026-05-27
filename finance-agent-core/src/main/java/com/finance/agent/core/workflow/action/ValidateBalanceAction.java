package com.finance.agent.core.workflow.action;

import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 校验借贷平衡动作
 */
@Slf4j
@Component
public class ValidateBalanceAction extends BaseWorkflowAction {

    private static final BigDecimal TOLERANCE = new BigDecimal("0.01");

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "校验借贷平衡");
        log.info("开始校验借贷平衡: debitTotal={}, creditTotal={}", ctx.getDebitTotal(), ctx.getCreditTotal());

        try {
            BigDecimal debitTotal = ctx.getDebitTotal();
            BigDecimal creditTotal = ctx.getCreditTotal();

            BigDecimal difference = debitTotal.subtract(creditTotal).abs();
            boolean balanced = difference.compareTo(TOLERANCE) <= 0;
            ctx.setBalanced(balanced);

            saveWorkflowContext(context, ctx);

            if (balanced) {
                log.info("借贷平衡校验通过: 借方={}, 贷方={}", debitTotal, creditTotal);
                sendEvent(context, WorkflowEvent.BALANCE_OK);
            } else {
                log.warn("借贷不平衡: 借方={}, 贷方={}, 差额={}", debitTotal, creditTotal, difference);
                sendEvent(context, WorkflowEvent.BALANCE_ERROR);
            }

        } catch (Exception e) {
            recordError(ctx, "校验借贷平衡失败", e);
            sendEvent(context, WorkflowEvent.ERROR);
        }
    }
}
