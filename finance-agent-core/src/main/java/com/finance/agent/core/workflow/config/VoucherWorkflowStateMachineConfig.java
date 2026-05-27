package com.finance.agent.core.workflow.config;

import com.finance.agent.core.workflow.WorkflowContext;
import com.finance.agent.core.workflow.WorkflowEvent;
import com.finance.agent.core.workflow.WorkflowState;
import com.finance.agent.core.workflow.action.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.StateMachineConfigurerAdapter;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.statemachine.guard.Guard;

import java.math.BigDecimal;

/**
 * 凭证生成工作流状态机配置
 */
@Slf4j
@Configuration
@EnableStateMachineFactory(name = "voucherStateMachineFactory")
@RequiredArgsConstructor
public class VoucherWorkflowStateMachineConfig extends StateMachineConfigurerAdapter<WorkflowState, WorkflowEvent> {

    private final ParseIntentAction parseIntentAction;
    private final ExtractEntitiesAction extractEntitiesAction;
    private final MatchTemplateAction matchTemplateAction;
    private final GenerateEntriesAction generateEntriesAction;
    private final ValidateBalanceAction validateBalanceAction;
    private final AutoCorrectAction autoCorrectAction;
    private final SaveVoucherAction saveVoucherAction;
    private final NotifyApprovalAction notifyApprovalAction;
    private final VoucherReflectionAction voucherReflectionAction;
    private final ReflectionReviseAction reflectionReviseAction;

    @Override
    public void configure(StateMachineStateConfigurer<WorkflowState, WorkflowEvent> states) throws Exception {
        states
            .withStates()
            .initial(WorkflowState.INIT)
            .state(WorkflowState.RUNNING)
            .state(WorkflowState.PARSING_INTENT, parseIntentAction)
            .state(WorkflowState.AWAIT_CLARIFICATION)
            .state(WorkflowState.EXTRACTING_ENTITIES, extractEntitiesAction)
            .state(WorkflowState.MATCHING_TEMPLATE, matchTemplateAction)
            .state(WorkflowState.GENERATING_ENTRIES, generateEntriesAction)
            .state(WorkflowState.VALIDATING_BALANCE, validateBalanceAction)
            .state(WorkflowState.AUTO_CORRECTING, autoCorrectAction)
            .state(WorkflowState.AWAIT_APPROVAL)
            .state(WorkflowState.REFLECTING, voucherReflectionAction)
            .state(WorkflowState.REFLECTION_REVISING, reflectionReviseAction)
            .state(WorkflowState.SAVING, saveVoucherAction)
            .state(WorkflowState.PAUSED)
            .end(WorkflowState.COMPLETED)
            .end(WorkflowState.FAILED)
            .end(WorkflowState.CANCELLED);
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<WorkflowState, WorkflowEvent> transitions) throws Exception {
        transitions
            // ========== 启动流程 ==========
            .withExternal()
                .source(WorkflowState.INIT).target(WorkflowState.PARSING_INTENT)
                .event(WorkflowEvent.START)
                .and()
            // ========== 解析意图 ==========
            .withExternal()
                .source(WorkflowState.PARSING_INTENT).target(WorkflowState.EXTRACTING_ENTITIES)
                .event(WorkflowEvent.INTENT_PARSED)
                .and()
            .withExternal()
                .source(WorkflowState.PARSING_INTENT).target(WorkflowState.AWAIT_CLARIFICATION)
                .event(WorkflowEvent.INTENT_AMBIGUOUS)
                .and()
            // ========== 等待澄清 ==========
            .withExternal()
                .source(WorkflowState.AWAIT_CLARIFICATION).target(WorkflowState.EXTRACTING_ENTITIES)
                .event(WorkflowEvent.CLARIFY)
                .and()
            .withExternal()
                .source(WorkflowState.AWAIT_CLARIFICATION).target(WorkflowState.CANCELLED)
                .event(WorkflowEvent.CANCEL)
                .and()
            // ========== 提取实体 ==========
            .withExternal()
                .source(WorkflowState.EXTRACTING_ENTITIES).target(WorkflowState.MATCHING_TEMPLATE)
                .event(WorkflowEvent.ENTITIES_EXTRACTED)
                .and()
            .withExternal()
                .source(WorkflowState.EXTRACTING_ENTITIES).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 匹配模板 ==========
            .withExternal()
                .source(WorkflowState.MATCHING_TEMPLATE).target(WorkflowState.GENERATING_ENTRIES)
                .event(WorkflowEvent.TEMPLATE_MATCHED)
                .and()
            .withExternal()
                .source(WorkflowState.MATCHING_TEMPLATE).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 生成分录 ==========
            .withExternal()
                .source(WorkflowState.GENERATING_ENTRIES).target(WorkflowState.VALIDATING_BALANCE)
                .event(WorkflowEvent.ENTRIES_GENERATED)
                .and()
            .withExternal()
                .source(WorkflowState.GENERATING_ENTRIES).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 校验借贷平衡 → 进入反思审查 ==========
            .withExternal()
                .source(WorkflowState.VALIDATING_BALANCE).target(WorkflowState.REFLECTING)
                .event(WorkflowEvent.BALANCE_OK)
                .and()
            .withExternal()
                .source(WorkflowState.VALIDATING_BALANCE).target(WorkflowState.AUTO_CORRECTING)
                .event(WorkflowEvent.BALANCE_ERROR)
                .and()
            // ========== 反思审查 ==========
            .withExternal()
                .source(WorkflowState.REFLECTING).target(WorkflowState.SAVING)
                .event(WorkflowEvent.REFLECTION_PASSED)
                .guard(noNeedApprovalGuard())
                .and()
            .withExternal()
                .source(WorkflowState.REFLECTING).target(WorkflowState.AWAIT_APPROVAL)
                .event(WorkflowEvent.REFLECTION_PASSED)
                .guard(needApprovalGuard())
                .action(notifyApprovalAction)
                .and()
            .withExternal()
                .source(WorkflowState.REFLECTING).target(WorkflowState.REFLECTION_REVISING)
                .event(WorkflowEvent.REFLECTION_FAILED)
                .and()
            // ========== 反思修正 ==========
            .withExternal()
                .source(WorkflowState.REFLECTION_REVISING).target(WorkflowState.REFLECTING)
                .event(WorkflowEvent.REFLECTION_REVISED)
                .and()
            // ========== 自动修正 ==========
            .withExternal()
                .source(WorkflowState.AUTO_CORRECTING).target(WorkflowState.VALIDATING_BALANCE)
                .event(WorkflowEvent.CORRECTED)
                .and()
            .withExternal()
                .source(WorkflowState.AUTO_CORRECTING).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 等待审批 ==========
            .withExternal()
                .source(WorkflowState.AWAIT_APPROVAL).target(WorkflowState.SAVING)
                .event(WorkflowEvent.APPROVE)
                .and()
            .withExternal()
                .source(WorkflowState.AWAIT_APPROVAL).target(WorkflowState.FAILED)
                .event(WorkflowEvent.REJECT)
                .and()
            .withExternal()
                .source(WorkflowState.AWAIT_APPROVAL).target(WorkflowState.CANCELLED)
                .event(WorkflowEvent.CANCEL)
                .and()
            // ========== 保存凭证 ==========
            .withExternal()
                .source(WorkflowState.SAVING).target(WorkflowState.COMPLETED)
                .event(WorkflowEvent.VOUCHER_SAVED)
                .and()
            .withExternal()
                .source(WorkflowState.SAVING).target(WorkflowState.FAILED)
                .event(WorkflowEvent.ERROR)
                .and()
            // ========== 失败重试 ==========
            .withExternal()
                .source(WorkflowState.FAILED).target(WorkflowState.RUNNING)
                .event(WorkflowEvent.RETRY)
                .guard(retryGuard())
                .and()
            // ========== 暂停/恢复 ==========
            .withExternal()
                .source(WorkflowState.RUNNING).target(WorkflowState.PAUSED)
                .event(WorkflowEvent.PAUSE)
                .and()
            .withExternal()
                .source(WorkflowState.PAUSED).target(WorkflowState.RUNNING)
                .event(WorkflowEvent.RESUME)
                .and();
    }

    /**
     * 判断是否需要审批（大于10万）
     */
    @Bean("voucherNeedApprovalGuard")
    public Guard<WorkflowState, WorkflowEvent> needApprovalGuard() {
        return context -> {
            WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

            if (ctx != null && ctx.getAmount() != null) {
                boolean needApproval = ctx.getAmount().compareTo(new BigDecimal("100000")) > 0;
                ctx.setNeedApproval(needApproval);
                log.info("审批判断: 金额={}, 需要审批={}", ctx.getAmount(), needApproval);
                return needApproval;
            }
            return false;
        };
    }

    /**
     * 判断是否不需要审批
     */
    @Bean("voucherNoNeedApprovalGuard")
    public Guard<WorkflowState, WorkflowEvent> noNeedApprovalGuard() {
        return context -> {
            WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);

            if (ctx != null && ctx.getAmount() != null) {
                boolean needApproval = ctx.getAmount().compareTo(new BigDecimal("100000")) > 0;
                ctx.setNeedApproval(needApproval);
                return !needApproval;
            }
            return true;
        };
    }

    /**
     * 判断是否可以重试
     */
    @Bean("voucherRetryGuard")
    public Guard<WorkflowState, WorkflowEvent> retryGuard() {
        return context -> {
            WorkflowContext ctx = context.getExtendedState()
                .get(WorkflowContext.class.getSimpleName(), WorkflowContext.class);
            return ctx != null && ctx.canRetry();
        };
    }
}
