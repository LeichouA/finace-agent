package com.finance.agent.core.workflow.action;

import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 解析用户意图动作
 *
 * 分析用户输入，判断意图类型
 */
@Slf4j
@Component
public class ParseIntentAction extends BaseWorkflowAction {

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "解析意图");
        log.info("开始解析用户意图: {}", ctx.getUserInput());

        try {
            String userInput = ctx.getUserInput();

            // 意图识别关键词
            String intent = null;
            boolean ambiguous = false;
            List<String> questions = new ArrayList<>();

            // 识别凭证生成意图
            if (containsAny(userInput, "生成凭证", "记账", "做账", "录入凭证", "生成分录")) {
                intent = "VOUCHER_GENERATION";
            } else if (containsAny(userInput, "收到", "收")) {
                intent = "RECEIVE_PAYMENT";
            } else if (containsAny(userInput, "支付", "付", "付款")) {
                intent = "MAKE_PAYMENT";
            } else if (containsAny(userInput, "销售", "卖出", "开票")) {
                intent = "SALES";
            } else if (containsAny(userInput, "采购", "购买", "进货")) {
                intent = "PURCHASE";
            } else if (containsAny(userInput, "报销", "费用")) {
                intent = "EXPENSE";
            } else if (containsAny(userInput, "工资", "薪资")) {
                intent = "SALARY";
            } else if (containsAny(userInput, "投资", "注资", "出资")) {
                intent = "INVESTMENT";
            }

            // 检查是否信息不完整
            if (intent != null) {
                // 检查金额
                if (!containsAmount(userInput)) {
                    ambiguous = true;
                    questions.add("请告诉我具体的金额是多少？");
                }

                // 检查是否有明确的主体
                if (intent.equals("RECEIVE_PAYMENT") && !containsCounterparty(userInput)) {
                    ambiguous = true;
                    questions.add("请问款项来源是？（如：XX公司、张三等）");
                }
            } else {
                // 无法识别意图
                ambiguous = true;
                questions.add("请问您想要执行什么操作？（如：生成凭证、查询余额、生成报表等）");
            }

            // 设置结果
            ctx.setIntent(intent);
            ctx.setIntentAmbiguous(ambiguous);
            ctx.setClarificationQuestions(questions);

            saveWorkflowContext(context, ctx);

            if (ambiguous) {
                log.info("用户意图模糊，需要澄清: questions={}", questions);
                sendEvent(context, WorkflowEvent.INTENT_AMBIGUOUS);
            } else {
                log.info("用户意图解析完成: intent={}", intent);
                sendEvent(context, WorkflowEvent.INTENT_PARSED);
            }

        } catch (Exception e) {
            recordError(ctx, "解析意图失败", e);
            sendEvent(context, WorkflowEvent.ERROR);
        }
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsAmount(String text) {
        Pattern pattern = Pattern.compile("(\\d+(\\.\\d+)?)\\s*(万|千元|元|块)");
        Matcher matcher = pattern.matcher(text);
        return matcher.find();
    }

    private boolean containsCounterparty(String text) {
        Pattern pattern = Pattern.compile("(收到|收到|来自)([\u4e00-\u9fa5]{2,4})");
        Matcher matcher = pattern.matcher(text);
        return matcher.find();
    }
}
