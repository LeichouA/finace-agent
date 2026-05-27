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
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 生成分录动作
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class GenerateEntriesAction extends BaseWorkflowAction {

    private final ObjectMapper objectMapper;

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "生成会计分录");
        log.info("开始生成会计分录: templateId={}, amount={}", ctx.getTemplateId(), ctx.getAmount());

        try {
            List<Map<String, Object>> entries = new ArrayList<>();
            String intent = ctx.getIntent();
            BigDecimal amount = ctx.getAmount();
            String summary = ctx.getSummary();

            switch (intent) {
                case "INVESTMENT":
                    entries.add(createEntry("1002", "银行存款", "debit", amount, summary));
                    entries.add(createEntry("4001", "实收资本", "credit", amount, summary));
                    break;
                case "RECEIVE_PAYMENT":
                    entries.add(createEntry("1002", "银行存款", "debit", amount, summary));
                    entries.add(createEntry("1122", "应收账款", "credit", amount, summary));
                    break;
                case "MAKE_PAYMENT":
                    entries.add(createEntry("2202", "应付账款", "debit", amount, summary));
                    entries.add(createEntry("1002", "银行存款", "credit", amount, summary));
                    break;
                case "SALES":
                    BigDecimal taxRate = new BigDecimal("0.13");
                    BigDecimal taxAmount = amount.multiply(taxRate).divide(BigDecimal.ONE.add(taxRate), 2, BigDecimal.ROUND_HALF_UP);
                    BigDecimal revenueAmount = amount.subtract(taxAmount);
                    entries.add(createEntry("1002", "银行存款", "debit", amount, summary));
                    entries.add(createEntry("6001", "主营业务收入", "credit", revenueAmount, "销售商品收入"));
                    entries.add(createEntry("2221", "应交税费-应交增值税(销项税额)", "credit", taxAmount, "销项税额"));
                    break;
                case "PURCHASE":
                    BigDecimal purchaseTaxRate = new BigDecimal("0.13");
                    BigDecimal purchaseTax = amount.multiply(purchaseTaxRate).divide(BigDecimal.ONE.add(purchaseTaxRate), 2, BigDecimal.ROUND_HALF_UP);
                    BigDecimal materialAmount = amount.subtract(purchaseTax);
                    entries.add(createEntry("1403", "原材料", "debit", materialAmount, "采购材料"));
                    entries.add(createEntry("2221", "应交税费-应交增值税(进项税额)", "debit", purchaseTax, "进项税额"));
                    entries.add(createEntry("1002", "银行存款", "credit", amount, summary));
                    break;
                case "EXPENSE":
                    entries.add(createEntry("6602", "管理费用", "debit", amount, summary));
                    entries.add(createEntry("1001", "库存现金", "credit", amount, summary));
                    break;
                case "SALARY":
                    entries.add(createEntry("2211", "应付职工薪酬", "debit", amount, summary));
                    entries.add(createEntry("1002", "银行存款", "credit", amount, summary));
                    break;
                default:
                    entries.add(createEntry("1002", "银行存款", "debit", amount, summary));
                    entries.add(createEntry("9999", "待处理", "credit", amount, summary));
            }

            String entriesJson = objectMapper.writeValueAsString(entries);
            ctx.setEntriesJson(entriesJson);

            BigDecimal debitTotal = entries.stream()
                .filter(e -> "debit".equals(e.get("direction")))
                .map(e -> new BigDecimal(e.get("amount").toString()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal creditTotal = entries.stream()
                .filter(e -> "credit".equals(e.get("direction")))
                .map(e -> new BigDecimal(e.get("amount").toString()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

            ctx.setDebitTotal(debitTotal);
            ctx.setCreditTotal(creditTotal);

            log.info("生成会计分录完成: entriesCount={}, debitTotal={}, creditTotal={}",
                entries.size(), debitTotal, creditTotal);

            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.ENTRIES_GENERATED);

        } catch (Exception e) {
            recordError(ctx, "生成会计分录失败", e);
            sendEvent(context, WorkflowEvent.ERROR);
        }
    }

    private Map<String, Object> createEntry(String accountCode, String accountName,
                                            String direction, BigDecimal amount, String summary) {
        Map<String, Object> entry = new HashMap<>();
        entry.put("accountCode", accountCode);
        entry.put("accountName", accountName);
        entry.put("direction", direction);
        entry.put("amount", amount);
        entry.put("summary", summary);
        return entry;
    }
}
