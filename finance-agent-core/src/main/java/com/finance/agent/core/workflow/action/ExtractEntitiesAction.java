package com.finance.agent.core.workflow.action;

import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 提取实体信息动作
 */
@Slf4j
@Component
public class ExtractEntitiesAction extends BaseWorkflowAction {

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "提取实体信息");
        log.info("开始提取实体信息: {}", ctx.getUserInput());

        try {
            String userInput = ctx.getUserInput();

            BigDecimal amount = extractAmount(userInput);
            ctx.setAmount(amount);
            log.info("提取金额: {}", amount);

            String counterparty = extractCounterparty(userInput);
            ctx.setCounterparty(counterparty);
            log.info("提取往来方: {}", counterparty);

            String summary = generateSummary(ctx);
            ctx.setSummary(summary);
            log.info("生成摘要: {}", summary);

            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.ENTITIES_EXTRACTED);

        } catch (Exception e) {
            recordError(ctx, "提取实体信息失败", e);
            sendEvent(context, WorkflowEvent.ERROR);
        }
    }

    private BigDecimal extractAmount(String text) {
        Pattern pattern1 = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*(万|千元|元|块)");
        Matcher matcher1 = pattern1.matcher(text);

        if (matcher1.find()) {
            BigDecimal amount = new BigDecimal(matcher1.group(1));
            String unit = matcher1.group(2);

            switch (unit) {
                case "万":
                    amount = amount.multiply(new BigDecimal("10000"));
                    break;
                case "千元":
                    amount = amount.multiply(new BigDecimal("1000"));
                    break;
            }
            return amount;
        }

        Pattern pattern2 = Pattern.compile("(\\d+(?:\\.\\d+)?)");
        Matcher matcher2 = pattern2.matcher(text);
        if (matcher2.find()) {
            return new BigDecimal(matcher2.group(1));
        }

        return BigDecimal.ZERO;
    }

    private String extractCounterparty(String text) {
        Pattern pattern1 = Pattern.compile("(收到|来自|支付给|付给|转账给)([\u4e00-\u9fa5a-zA-Z0-9]{2,20}?)(的|款项|货款|投资款|$)");
        Matcher matcher1 = pattern1.matcher(text);
        if (matcher1.find()) {
            return matcher1.group(2).trim();
        }

        Pattern pattern2 = Pattern.compile("([\u4e00-\u9fa5]{2,4})(投资款|货款|款项)");
        Matcher matcher2 = pattern2.matcher(text);
        if (matcher2.find()) {
            return matcher2.group(1).trim();
        }

        return "";
    }

    private String generateSummary(WorkflowContext ctx) {
        StringBuilder summary = new StringBuilder();
        String intent = ctx.getIntent();
        String counterparty = ctx.getCounterparty();
        BigDecimal amount = ctx.getAmount();

        if ("RECEIVE_PAYMENT".equals(intent)) {
            summary.append("收到");
            if (counterparty != null && !counterparty.isEmpty()) {
                summary.append(counterparty);
            }
            summary.append("款项");
        } else if ("MAKE_PAYMENT".equals(intent)) {
            summary.append("支付");
            if (counterparty != null && !counterparty.isEmpty()) {
                summary.append(counterparty);
            }
            summary.append("款项");
        } else if ("INVESTMENT".equals(intent)) {
            summary.append("收到");
            if (counterparty != null && !counterparty.isEmpty()) {
                summary.append(counterparty);
            }
            summary.append("投资款");
        } else if ("SALES".equals(intent)) {
            summary.append("销售商品收入");
        } else if ("PURCHASE".equals(intent)) {
            summary.append("采购材料支出");
        } else if ("EXPENSE".equals(intent)) {
            summary.append("费用报销");
        } else if ("SALARY".equals(intent)) {
            summary.append("发放工资");
        } else {
            summary.append("业务处理");
        }

        if (amount != null && amount.compareTo(BigDecimal.ZERO) > 0) {
            summary.append(String.format(" %.2f元", amount));
        }

        return summary.toString();
    }
}
