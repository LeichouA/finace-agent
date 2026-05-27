package com.finance.agent.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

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
@Schema(description = "工作流状态响应")
public class WorkflowResponse {

    @Schema(description = "工作流ID")
    private String workflowId;

    @Schema(description = "工作流类型")
    private String workflowType;

    @Schema(description = "当前状态")
    private String state;

    @Schema(description = "状态标签（中文）")
    private String stateLabel;

    @Schema(description = "状态描述")
    private String stateDescription;

    @Schema(description = "当前步骤")
    private String currentStep;

    @Schema(description = "已执行步骤数")
    private int executedSteps;

    @Schema(description = "是否为终态")
    private boolean terminal;

    @Schema(description = "是否需要人工介入")
    private boolean needsHumanIntervention;

    @Schema(description = "创建时间")
    private LocalDateTime createTime;

    @Schema(description = "更新时间")
    private LocalDateTime updateTime;

    // ========== 业务数据 ==========

    @Schema(description = "用户输入")
    private String userInput;

    @Schema(description = "提取的金额")
    private BigDecimal amount;

    @Schema(description = "生成的凭证ID")
    private String voucherId;

    @Schema(description = "凭证号")
    private String voucherNo;

    @Schema(description = "摘要")
    private String summary;

    @Schema(description = "分录列表")
    private List<Map<String, Object>> entries;

    @Schema(description = "借方合计")
    private BigDecimal debitTotal;

    @Schema(description = "贷方合计")
    private BigDecimal creditTotal;

    @Schema(description = "是否需要审批")
    private boolean needApproval;

    @Schema(description = "审批人")
    private String approver;

    @Schema(description = "澄清问题列表")
    private List<String> clarificationQuestions;

    // ========== 错误信息 ==========

    @Schema(description = "错误信息")
    private String errorMessage;

    @Schema(description = "是否可重试")
    private boolean canRetry;
}
