package com.finance.agent.core.workflow.action;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 保存凭证动作
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SaveVoucherAction extends BaseWorkflowAction {

    private final ObjectMapper objectMapper;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "保存凭证");
        log.info("开始保存凭证");

        try {
            String voucherId = UUID.randomUUID().toString().replace("-", "");
            String voucherNo = generateVoucherNo();

            ctx.setVoucherId(voucherId);
            ctx.setVoucherNo(voucherNo);

            @SuppressWarnings("unchecked")
            List<Map<String, Object>> entries = objectMapper.readValue(ctx.getEntriesJson(), List.class);

            log.info("=== 凭证保存信息 ===");
            log.info("凭证号: {}", voucherNo);
            log.info("摘要: {}", ctx.getSummary());
            log.info("金额: {}", ctx.getAmount());
            log.info("分录数: {}", entries.size());
            log.info("借方合计: {}", ctx.getDebitTotal());
            log.info("贷方合计: {}", ctx.getCreditTotal());

            for (Map<String, Object> entry : entries) {
                log.info("  {} {} {} {} {}",
                    entry.get("direction").equals("debit") ? "借" : "贷",
                    entry.get("accountCode"),
                    entry.get("accountName"),
                    entry.get("amount"),
                    entry.get("summary")
                );
            }

            log.info("凭证保存完成: voucherId={}, voucherNo={}", voucherId, voucherNo);

            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.VOUCHER_SAVED);

        } catch (Exception e) {
            recordError(ctx, "保存凭证失败", e);
            sendEvent(context, WorkflowEvent.ERROR);
        }
    }

    private String generateVoucherNo() {
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        int seq = (int) (Math.random() * 999) + 1;
        return String.format("记-%s-%03d", date, seq);
    }
}
