package com.finance.agent.core.workflow.action;

import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.statemachine.StateContext;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;

/**
 * 匹配凭证模板动作
 */
@Slf4j
@Component
public class MatchTemplateAction extends BaseWorkflowAction {

    private static final Map<String, TemplateInfo> TEMPLATE_MAP = new HashMap<>();

    static {
        TEMPLATE_MAP.put("INVESTMENT", new TemplateInfo("T001", "收到投资款"));
        TEMPLATE_MAP.put("RECEIVE_PAYMENT", new TemplateInfo("T002", "收到款项"));
        TEMPLATE_MAP.put("MAKE_PAYMENT", new TemplateInfo("T003", "支付款项"));
        TEMPLATE_MAP.put("SALES", new TemplateInfo("T004", "销售商品"));
        TEMPLATE_MAP.put("PURCHASE", new TemplateInfo("T005", "采购材料"));
        TEMPLATE_MAP.put("EXPENSE", new TemplateInfo("T006", "费用报销"));
        TEMPLATE_MAP.put("SALARY", new TemplateInfo("T007", "发放工资"));
    }

    @Override
    public void execute(StateContext<WorkflowState, WorkflowEvent> context) {
        WorkflowContext ctx = getWorkflowContext(context);
        if (ctx == null) {
            log.error("工作流上下文为空");
            return;
        }

        updateProgress(ctx, "匹配凭证模板");
        log.info("开始匹配凭证模板: intent={}", ctx.getIntent());

        try {
            String intent = ctx.getIntent();
            TemplateInfo template = TEMPLATE_MAP.get(intent);

            if (template != null) {
                ctx.setTemplateId(template.id);
                ctx.setTemplateName(template.name);
                log.info("匹配模板成功: id={}, name={}", template.id, template.name);
            } else {
                ctx.setTemplateId("T_DEFAULT");
                ctx.setTemplateName("通用凭证");
                log.info("使用默认模板");
            }

            saveWorkflowContext(context, ctx);
            sendEvent(context, WorkflowEvent.TEMPLATE_MATCHED);

        } catch (Exception e) {
            recordError(ctx, "匹配凭证模板失败", e);
            sendEvent(context, WorkflowEvent.ERROR);
        }
    }

    private static class TemplateInfo {
        String id;
        String name;

        TemplateInfo(String id, String name) {
            this.id = id;
            this.name = name;
        }
    }
}
