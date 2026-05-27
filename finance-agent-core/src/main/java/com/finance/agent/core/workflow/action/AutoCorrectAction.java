package com.finance.agent.core.workflow.action;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 自动修正动作
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AutoCorrectAction extends BaseWorkflowAction {

    private final ObjectMapper objectMapper;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "自动修正借贷差额");
        log.info("开始自动修正借贷差额");

        try {
            BigDecimal debitTotal = ctx.getDebitTotal();
            BigDecimal creditTotal = ctx.getCreditTotal();
            BigDecimal difference = debitTotal.subtract(creditTotal);

            log.info("差额计算: 借方={}, 贷方={}, 差额={}", debitTotal, creditTotal, difference);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> entries = objectMapper.readValue(ctx.getEntriesJson(), List.class);

            if (difference.compareTo(BigDecimal.ZERO) > 0) {
                log.info("借方大于贷方，添加贷方调整分录");
                Map<String, Object> adjustment = new HashMap<>();
                adjustment.put("accountCode", "6602");
                adjustment.put("accountName", "管理费用-其他");
                adjustment.put("direction", "credit");
                adjustment.put("amount", difference.abs());
                adjustment.put("summary", "借贷差额调整");
                entries.add(adjustment);
                ctx.setCreditTotal(creditTotal.add(difference.abs()));
            } else if (difference.compareTo(BigDecimal.ZERO) < 0) {
                log.info("贷方大于借方，添加借方调整分录");
                Map<String, Object> adjustment = new HashMap<>();
                adjustment.put("accountCode", "6602");
                adjustment.put("accountName", "管理费用-其他");
                adjustment.put("direction", "debit");
                adjustment.put("amount", difference.abs());
                adjustment.put("summary", "借贷差额调整");
                entries.add(adjustment);
                ctx.setDebitTotal(debitTotal.add(difference.abs()));
            }

            ctx.setEntriesJson(objectMapper.writeValueAsString(entries));
            ctx.setBalanced(true);

            log.info("自动修正完成，修正后: 借方={}, 贷方={}", ctx.getDebitTotal(), ctx.getCreditTotal());

            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.CORRECTED);

        } catch (Exception e) {
            recordError(ctx, "自动修正失败", e);
            sendEvent(context, WorkflowEvent.ERROR);
        }
    }
}
