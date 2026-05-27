package com.finance.agent.core.workflow;

/**
 * 工作流事件枚举
 *
 * 定义触发状态转换的所有事件
 */
public enum WorkflowEvent {

    // ========== 生命周期事件 ==========
    /**
     * 启动工作流
     */
    START("启动", "启动工作流执行"),

    /**
     * 暂停工作流
     */
    PAUSE("暂停", "暂停当前执行"),

    /**
     * 恢复工作流
     */
    RESUME("恢复", "恢复暂停的工作流"),

    /**
     * 取消工作流
     */
    CANCEL("取消", "取消工作流执行"),

    /**
     * 重试
     */
    RETRY("重试", "失败后重试"),

    // ========== 执行结果事件 ==========
    /**
     * 步骤成功
     */
    SUCCESS("成功", "当前步骤执行成功"),

    /**
     * 步骤失败
     */
    FAIL("失败", "当前步骤执行失败"),

    /**
     * 发现异常
     */
    ERROR("异常", "执行过程中发现异常"),

    // ========== 用户交互事件 ==========
    /**
     * 用户澄清
     */
    CLARIFY("澄清", "用户提供澄清信息"),

    /**
     * 审批通过
     */
    APPROVE("审批通过", "人工审批通过"),

    /**
     * 审批拒绝
     */
    REJECT("审批拒绝", "人工审批拒绝"),

    // ========== 凭证生成流程事件 ==========
    /**
     * 意图解析完成
     */
    INTENT_PARSED("意图解析完成", "用户意图已解析"),

    /**
     * 意图模糊
     */
    INTENT_AMBIGUOUS("意图模糊", "用户意图需要澄清"),

    /**
     * 实体提取完成
     */
    ENTITIES_EXTRACTED("实体提取完成", "关键信息已提取"),

    /**
     * 模板匹配完成
     */
    TEMPLATE_MATCHED("模板匹配完成", "凭证模板已匹配"),

    /**
     * 分录生成完成
     */
    ENTRIES_GENERATED("分录生成完成", "会计分录已生成"),

    /**
     * 借贷平衡
     */
    BALANCE_OK("借贷平衡", "借贷平衡校验通过"),

    /**
     * 借贷不平衡
     */
    BALANCE_ERROR("借贷不平衡", "借贷平衡校验失败"),

    /**
     * 修正完成
     */
    CORRECTED("修正完成", "自动修正完成"),

    /**
     * 需要审批
     */
    NEED_APPROVAL("需要审批", "大额凭证需要审批"),

    /**
     * 凭证保存完成
     */
    VOUCHER_SAVED("凭证保存完成", "凭证已保存"),

    // ========== 反思流程事件 ==========
    /**
     * 反思通过
     */
    REFLECTION_PASSED("反思通过", "AI自我审查通过"),

    /**
     * 反思不通过，需修正
     */
    REFLECTION_FAILED("反思不通过", "AI自我审查发现问题，需要修正"),

    /**
     * 反思修正完成
     */
    REFLECTION_REVISED("反思修正完成", "根据反思意见修正完成"),

    // ========== 月末结账流程事件 ==========
    /**
     * 检查完成
     */
    CHECK_COMPLETE("检查完成", "检查步骤完成"),

    /**
     * 发现问题
     */
    ISSUE_FOUND("发现问题", "检查发现问题"),

    /**
     * 折旧计提完成
     */
    DEPRECIATION_DONE("折旧计提完成", "折旧已计提"),

    /**
     * 损益结转完成
     */
    PROFIT_LOSS_CLOSED("损益结转完成", "损益已结转"),

    /**
     * 报表生成完成
     */
    REPORTS_GENERATED("报表生成完成", "财务报表已生成"),

    /**
     * 报表校验通过
     */
    REPORTS_VALID("报表校验通过", "报表平衡校验通过"),

    /**
     * 报表校验失败
     */
    REPORTS_INVALID("报表校验失败", "报表平衡校验失败"),

    // ========== 任务规划流程事件 ==========
    /**
     * 任务分解完成
     */
    TASKS_DECOMPOSED("任务分解完成", "复杂任务已分解为子任务"),

    /**
     * 任务分解失败
     */
    DECOMPOSITION_FAILED("任务分解失败", "无法分解任务"),

    /**
     * 计划生成完成
     */
    PLAN_GENERATED("计划生成完成", "执行计划已生成"),

    /**
     * 任务执行完成
     */
    TASK_COMPLETED("任务执行完成", "单个任务执行完成"),

    /**
     * 任务执行失败
     */
    TASK_FAILED("任务执行失败", "单个任务执行失败"),

    /**
     * 计划执行完成
     */
    PLAN_COMPLETED("计划执行完成", "所有任务执行完成"),

    /**
     * 需要调整计划
     */
    PLAN_ADJUSTMENT_NEEDED("需要调整计划", "执行结果需要调整计划"),

    /**
     * 计划调整完成
     */
    PLAN_ADJUSTED("计划调整完成", "计划已调整"),

    /**
     * 结果汇总完成
     */
    RESULTS_AGGREGATED("结果汇总完成", "执行结果已汇总");

    private final String label;
    private final String description;

    WorkflowEvent(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }
}
