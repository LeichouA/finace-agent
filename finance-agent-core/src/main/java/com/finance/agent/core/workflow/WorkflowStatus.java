package com.finance.agent.core.workflow;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 工作流状态响应
 *
 * 用于返回工作流当前状态给前端
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowStatus implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 工作流ID
     */
    private String workflowId;

    /**
     * 工作流类型
     */
    private String workflowType;

    /**
     * 当前状态
     */
    private String state;

    /**
     * 状态标签（中文）
     */
    private String stateLabel;

    /**
     * 状态描述
     */
    private String stateDescription;

    /**
     * 当前步骤
     */
    private String currentStep;

    /**
     * 已执行步骤数
     */
    private int executedSteps;

    /**
     * 是否为终态
     */
    private boolean terminal;

    /**
     * 是否需要人工介入
     */
    private boolean needsHumanIntervention;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;

    // ========== 业务数据 ==========

    /**
     * 用户输入
     */
    private String userInput;

    /**
     * 提取的金额
     */
    private BigDecimal amount;

    /**
     * 生成的凭证ID
     */
    private String voucherId;

    /**
     * 凭证号
     */
    private String voucherNo;

    /**
     * 摘要
     */
    private String summary;

    /**
     * 分录列表
     */
    private List<Map<String, Object>> entries;

    /**
     * 借方合计
     */
    private BigDecimal debitTotal;

    /**
     * 贷方合计
     */
    private BigDecimal creditTotal;

    /**
     * 是否需要审批
     */
    private boolean needApproval;

    /**
     * 审批人
     */
    private String approver;

    /**
     * 澄清问题列表
     */
    private List<String> clarificationQuestions;

    // ========== 错误信息 ==========

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 错误堆栈
     */
    private String errorStack;

    /**
     * 是否可重试
     */
    private boolean canRetry;

    /**
     * 从工作流上下文构建状态响应
     */
    public static WorkflowStatus fromContext(WorkflowContext ctx, WorkflowState state) {
        return WorkflowStatus.builder()
            .workflowId(ctx.getWorkflowId())
            .workflowType(ctx.getWorkflowType() != null ? ctx.getWorkflowType().getLabel() : "")
            .state(state.name())
            .stateLabel(state.getLabel())
            .stateDescription(state.getDescription())
            .currentStep(ctx.getCurrentStep())
            .executedSteps(ctx.getExecutedSteps())
            .terminal(state.isTerminal())
            .needsHumanIntervention(state.needsHumanIntervention())
            .createTime(ctx.getCreateTime())
            .updateTime(ctx.getUpdateTime())
            .userInput(ctx.getUserInput())
            .amount(ctx.getAmount())
            .voucherId(ctx.getVoucherId())
            .voucherNo(ctx.getVoucherNo())
            .summary(ctx.getSummary())
            .debitTotal(ctx.getDebitTotal())
            .creditTotal(ctx.getCreditTotal())
            .needApproval(ctx.isNeedApproval())
            .approver(ctx.getApprover())
            .clarificationQuestions(ctx.getClarificationQuestions())
            .errorMessage(ctx.getErrorMessage())
            .errorStack(ctx.getErrorStack())
            .canRetry(ctx.canRetry())
            .build();
    }
}
