package com.finance.agent.core.workflow;

import com.finance.agent.core.planning.model.ExecutionPlan;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作流上下文
 *
 * 在状态机各状态之间传递的数据载体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkflowContext implements Serializable {

    private static final long serialVersionUID = 1L;

    // ========== 基础信息 ==========
    /**
     * 工作流ID
     */
    private String workflowId;

    /**
     * 工作流类型
     */
    private WorkflowType workflowType;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 最后更新时间
     */
    private LocalDateTime updateTime;

    /**
     * 当前步骤名称
     */
    private String currentStep;

    /**
     * 已执行步骤数
     */
    private int executedSteps;

    // ========== 用户输入 ==========
    /**
     * 用户原始输入
     */
    private String userInput;

    // ========== 凭证生成相关 ==========
    /**
     * 解析后的意图
     */
    private String intent;

    /**
     * 意图是否模糊
     */
    private boolean intentAmbiguous;

    /**
     * 澄清问题列表
     */
    @Builder.Default
    private List<String> clarificationQuestions = new ArrayList<>();

    /**
     * 用户澄清回答
     */
    private String clarificationAnswer;

    /**
     * 提取的金额
     */
    private BigDecimal amount;

    /**
     * 提取的摘要
     */
    private String summary;

    /**
     * 提取的往来单位
     */
    private String counterparty;

    /**
     * 匹配的模板ID
     */
    private String templateId;

    /**
     * 模板名称
     */
    private String templateName;

    /**
     * 生成的分录（JSON格式）
     */
    private String entriesJson;

    /**
     * 借方合计
     */
    private BigDecimal debitTotal;

    /**
     * 贷方合计
     */
    private BigDecimal creditTotal;

    /**
     * 是否借贷平衡
     */
    private boolean balanced;

    /**
     * 生成的凭证ID
     */
    private String voucherId;

    /**
     * 凭证号
     */
    private String voucherNo;

    // ========== 审批相关 ==========
    /**
     * 是否需要审批
     */
    private boolean needApproval;

    /**
     * 审批人
     */
    private String approver;

    /**
     * 审批意见
     */
    private String approvalComment;

    /**
     * 审批时间
     */
    private LocalDateTime approvalTime;

    // ========== AI反思相关 ==========
    /**
     * 反思轮次
     */
    @Builder.Default
    private int reflectionRound = 0;

    /**
     * 最大反思轮次
     */
    @Builder.Default
    private int maxReflectionRounds = 3;

    /**
     * 反思评分
     */
    private int reflectionScore;

    /**
     * 反思是否通过
     */
    private boolean reflectionPassed;

    /**
     * 反思发现的问题（JSON格式）
     */
    private String reflectionIssuesJson;

    /**
     * 反思建议
     */
    private String reflectionSuggestion;

    /**
     * 反思历史（每轮反思的摘要）
     */
    @Builder.Default
    private List<String> reflectionHistory = new ArrayList<>();

    // ========== 月末结账相关 ==========
    /**
     * 会计期间
     */
    private String period;

    /**
     * 未记账凭证数
     */
    private int unpostedCount;

    /**
     * 未审核凭证数
     */
    private int unauditedCount;

    /**
     * 生成的报表类型列表
     */
    @Builder.Default
    private List<String> generatedReports = new ArrayList<>();

    // ========== 任务规划相关 ==========
    /**
     * 执行计划（任务分解后的执行计划）
     */
    private ExecutionPlan executionPlan;

    /**
     * 当前执行的任务ID
     */
    private String currentTaskId;

    /**
     * 任务规划模式（是否启用智能任务分解）
     */
    @Builder.Default
    private boolean planningEnabled = false;

    /**
     * 是否需要动态调整计划
     */
    @Builder.Default
    private boolean needPlanAdjustment = false;

    // ========== 错误处理 ==========
    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 错误堆栈
     */
    private String errorStack;

    /**
     * 重试次数
     */
    @Builder.Default
    private int retryCount = 0;

    /**
     * 最大重试次数
     */
    @Builder.Default
    private int maxRetryCount = 3;

    // ========== 扩展数据 ==========
    /**
     * 扩展数据存储
     */
    @Builder.Default
    private Map<String, Object> extendedData = new HashMap<>();

    /**
     * 添加扩展数据
     */
    public void addExtendedData(String key, Object value) {
        if (extendedData == null) {
            extendedData = new HashMap<>();
        }
        extendedData.put(key, value);
    }

    /**
     * 获取扩展数据
     */
    @SuppressWarnings("unchecked")
    public <T> T getExtendedData(String key) {
        if (extendedData == null) {
            return null;
        }
        return (T) extendedData.get(key);
    }

    /**
     * 判断是否可以重试
     */
    public boolean canRetry() {
        return retryCount < maxRetryCount;
    }

    /**
     * 增加重试次数
     */
    public void incrementRetry() {
        this.retryCount++;
    }

    /**
     * 工作流类型枚举
     */
    public enum WorkflowType {
        /**
         * 凭证生成
         */
        VOUCHER_GENERATION("凭证生成"),

        /**
         * 月末结账
         */
        MONTH_END_CLOSING("月末结账"),

        /**
         * 供应商分析
         */
        VENDOR_ANALYSIS("供应商分析"),

        /**
         * 财务审计
         */
        FINANCIAL_AUDIT("财务审计"),

        /**
         * 税务计算
         */
        TAX_CALCULATION("税务计算"),

        /**
         * 复杂任务规划（多任务编排）
         */
        TASK_PLANNING("复杂任务规划"),

        /**
         * 综合财务分析
         */
        COMPREHENSIVE_ANALYSIS("综合财务分析");

        private final String label;

        WorkflowType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
