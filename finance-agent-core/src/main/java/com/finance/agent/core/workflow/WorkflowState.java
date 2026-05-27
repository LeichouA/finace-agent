package com.finance.agent.core.workflow;

/**
 * 工作流状态枚举
 *
 * 定义 Agentic Workflow 的所有可能状态
 */
public enum WorkflowState {

    // ========== 通用状态 ==========
    /**
     * 初始状态
     */
    INIT("初始", "工作流已创建，等待启动"),

    /**
     * 执行中
     */
    RUNNING("执行中", "工作流正在执行"),

    /**
     * 已暂停
     */
    PAUSED("已暂停", "工作流已暂停，可恢复"),

    /**
     * 已完成
     */
    COMPLETED("已完成", "工作流执行成功"),

    /**
     * 已失败
     */
    FAILED("已失败", "工作流执行失败"),

    /**
     * 已取消
     */
    CANCELLED("已取消", "工作流被用户取消"),

    // ========== 凭证生成流程状态 ==========
    /**
     * 解析意图中
     */
    PARSING_INTENT("解析意图", "正在理解用户意图"),

    /**
     * 等待用户澄清
     */
    AWAIT_CLARIFICATION("等待澄清", "用户意图模糊，等待澄清"),

    /**
     * 提取实体中
     */
    EXTRACTING_ENTITIES("提取实体", "正在提取金额、科目等关键信息"),

    /**
     * 匹配模板中
     */
    MATCHING_TEMPLATE("匹配模板", "正在匹配凭证模板"),

    /**
     * 生成分录中
     */
    GENERATING_ENTRIES("生成分录", "正在生成会计分录"),

    /**
     * 校验借贷平衡
     */
    VALIDATING_BALANCE("校验平衡", "正在校验借贷是否平衡"),

    /**
     * 自动修正中
     */
    AUTO_CORRECTING("自动修正", "借贷不平，正在自动修正"),

    /**
     * 等待人工审批
     */
    AWAIT_APPROVAL("等待审批", "大额凭证，等待人工审批"),

    /**
     * AI反思审查中
     */
    REFLECTING("反思审查", "AI正在自我审查生成的分录质量"),

    /**
     * 反思修正中（根据反思意见重新生成）
     */
    REFLECTION_REVISING("反思修正", "根据反思意见重新生成分录"),

    /**
     * 保存凭证中
     */
    SAVING("保存中", "正在保存凭证到数据库"),

    // ========== 月末结账流程状态 ==========
    /**
     * 检查未记账凭证
     */
    CHECKING_UNPOSTED("检查未记账", "正在检查是否有未记账凭证"),

    /**
     * 检查未审核凭证
     */
    CHECKING_UNAUDITED("检查未审核", "正在检查是否有未审核凭证"),

    /**
     * 计提折旧中
     */
    ACCRUING_DEPRECIATION("计提折旧", "正在计提固定资产折旧"),

    /**
     * 结转损益中
     */
    CLOSING_PROFIT_LOSS("结转损益", "正在结转损益类科目"),

    /**
     * 生成报表中
     */
    GENERATING_REPORTS("生成报表", "正在生成财务报表"),

    /**
     * 校验报表平衡
     */
    VALIDATING_REPORTS("校验报表", "正在校验报表平衡性"),

    // ========== 任务规划流程状态 ==========
    /**
     * 任务分解中
     */
    PLANNING_TASKS("任务分解", "正在将复杂任务分解为子任务"),

    /**
     * 生成执行计划中
     */
    GENERATING_PLAN("生成计划", "正在生成任务执行计划"),

    /**
     * 执行计划中
     */
    EXECUTING_PLAN("执行计划", "正在执行任务计划"),

    /**
     * 计划调整中
     */
    ADJUSTING_PLAN("调整计划", "根据执行结果调整计划"),

    /**
     * 汇总结果中
     */
    AGGREGATING_RESULTS("汇总结果", "正在汇总各任务执行结果");

    private final String label;
    private final String description;

    WorkflowState(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 判断是否为终态
     */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }

    /**
     * 判断是否需要人工介入
     */
    public boolean needsHumanIntervention() {
        return this == AWAIT_CLARIFICATION || this == AWAIT_APPROVAL;
    }
}
