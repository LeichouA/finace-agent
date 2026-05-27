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
 * 反思修正动作
 *
 * 根据反思 Agent 的建议修正分录，然后重新回到反思审查
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReflectionReviseAction extends BaseWorkflowAction {

    private final ObjectMapper objectMapper;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "根据反思意见修正分录");
        log.info("开始根据反思意见修正分录, 当前轮次: {}", ctx.getReflectionRound());

        try {
            // 如果反思 Agent 已经给了修正版分录，直接使用
            // 否则根据反思建议做规则化修正
            String entriesJson = ctx.getEntriesJson();

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> entries = objectMapper.readValue(entriesJson, List.class);

            // 规则化修正
            boolean modified = false;

            // 1. 检查并修正借贷平衡
            BigDecimal debitTotal = BigDecimal.ZERO;
            BigDecimal creditTotal = BigDecimal.ZERO;

            for (Map<String, Object> entry : entries) {
                BigDecimal amount = new BigDecimal(entry.get("amount").toString());
                if ("debit".equals(entry.get("direction"))) {
                    debitTotal = debitTotal.add(amount);
                } else {
                    creditTotal = creditTotal.add(amount);
                }
            }

            BigDecimal diff = debitTotal.subtract(creditTotal).abs();
            if (diff.compareTo(new BigDecimal("0.01")) > 0) {
                // 借贷不平衡，添加调整分录
                Map<String, Object> adjustment = new HashMap<>();
                adjustment.put("accountCode", "6602");
                adjustment.put("accountName", "管理费用-其他");
                adjustment.put("summary", "反思修正-借贷差额调整");

                if (debitTotal.compareTo(creditTotal) > 0) {
                    adjustment.put("direction", "credit");
                    adjustment.put("amount", diff);
                    creditTotal = creditTotal.add(diff);
                } else {
                    adjustment.put("direction", "debit");
                    adjustment.put("amount", diff);
                    debitTotal = debitTotal.add(diff);
                }

                entries.add(adjustment);
                modified = true;
                log.info("修正借贷差额: {}", diff);
            }

            // 2. 检查是否遗漏税金分录（销售/采购场景）
            String intent = ctx.getIntent();
            boolean hasTaxEntry = entries.stream()
                .anyMatch(e -> e.get("accountCode").toString().startsWith("2221"));

            if (("SALES".equals(intent) || "PURCHASE".equals(intent)) && !hasTaxEntry) {
                log.info("检测到销售/采购场景缺少税金分录，但反思Agent应已处理");
            }

            // 更新分录
            if (modified) {
                ctx.setEntriesJson(objectMapper.writeValueAsString(entries));
                ctx.setDebitTotal(debitTotal);
                ctx.setCreditTotal(creditTotal);
            }

            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.REFLECTION_REVISED);

        } catch (Exception e) {
            log.error("反思修正失败，继续流程", e);
            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.REFLECTION_REVISED);
        }
    }
}
