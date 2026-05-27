package com.finance.agent.core.planning.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 子任务
 *
 * 执行计划中的最小执行单元
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubTask implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 任务ID
     */
    private String taskId;

    /**
     * 任务名称
     */
    private String name;

    /**
     * 任务描述
     */
    private String description;

    /**
     * 任务类型
     */
    private TaskType type;

    /**
     * 执行优先级（数值越小优先级越高）
     */
    @Builder.Default
    private int priority = 100;

    /**
     * 任务状态
     */
    @Builder.Default
    private TaskStatus status = TaskStatus.PENDING;

    /**
     * 执行器类型（决定由哪个Agent执行）
     */
    private ExecutorType executorType;

    /**
     * 目标Agent名称
     */
    private String targetAgent;

    /**
     * 目标工具名称
     */
    private String targetTool;

    /**
     * 输入参数
     */
    @Builder.Default
    private Map<String, Object> inputParams = new HashMap<>();

    /**
     * 输出结果
     */
    private TaskResult result;

    /**
     * 重试次数
     */
    @Builder.Default
    private int retryCount = 0;

    /**
     * 最大重试次数
     */
    @Builder.Default
    private int maxRetries = 3;

    /**
     * 超时时间（秒）
     */
    @Builder.Default
    private int timeoutSeconds = 60;

    /**
     * 是否可跳过（失败时是否允许继续）
     */
    @Builder.Default
    private boolean skippable = false;

    /**
     * 是否必须成功（影响整体计划状态）
     */
    @Builder.Default
    private boolean required = true;

    /**
     * 前置条件（自然语言描述）
     */
    private String precondition;

    /**
     * 预期输出描述
     */
    private String expectedOutput;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 开始时间
     */
    private LocalDateTime startTime;

    /**
     * 结束时间
     */
    private LocalDateTime endTime;

    /**
     * 执行日志
     */
    @Builder.Default
    private List<String> logs = new ArrayList<>();

    /**
     * 任务类型枚举
     */
    public enum TaskType {
        /**
         * 数据查询
         */
        QUERY("数据查询"),

        /**
         * 数据处理
         */
        PROCESS("数据处理"),

        /**
         * 凭证生成
         */
        VOUCHER("凭证生成"),

        /**
         * 报表生成
         */
        REPORT("报表生成"),

        /**
         * 审计检查
         */
        AUDIT("审计检查"),

        /**
         * 税务计算
         */
        TAX("税务计算"),

        /**
         * 数据分析
         */
        ANALYSIS("数据分析"),

        /**
         * 外部调用
         */
        EXTERNAL("外部调用"),

        /**
         * 人工审批
         */
        APPROVAL("人工审批"),

        /**
         * 条件判断
         */
        CONDITION("条件判断"),

        /**
         * 循环迭代
         */
        LOOP("循环迭代");

        private final String label;

        TaskType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 任务状态枚举
     */
    public enum TaskStatus {
        /**
         * 待执行
         */
        PENDING("待执行", false),

        /**
         * 执行中
         */
        RUNNING("执行中", false),

        /**
         * 成功
         */
        SUCCESS("成功", true),

        /**
         * 失败
         */
        FAILED("失败", true),

        /**
         * 已跳过
         */
        SKIPPED("已跳过", true),

        /**
         * 已取消
         */
        CANCELLED("已取消", true),

        /**
         * 等待重试
         */
        RETRYING("等待重试", false);

        private final String label;
        private final boolean terminal;

        TaskStatus(String label, boolean terminal) {
            this.label = label;
            this.terminal = terminal;
        }

        public String getLabel() {
            return label;
        }

        public boolean isTerminal() {
            return terminal;
        }
    }

    /**
     * 执行器类型枚举
     */
    public enum ExecutorType {
        /**
         * VoucherAgent
         */
        VOUCHER_AGENT("凭证Agent"),

        /**
         * QueryAgent
         */
        QUERY_AGENT("查询Agent"),

        /**
         * AuditAgent
         */
        AUDIT_AGENT("审计Agent"),

        /**
         * TaxAgent
         */
        TAX_AGENT("税务Agent"),

        /**
         * ReportAgent
         */
        REPORT_AGENT("报表Agent"),

        /**
         * 通用LLM
         */
        LLM("通用LLM"),

        /**
         * 系统工具
         */
        SYSTEM("系统工具"),

        /**
         * 人工
         */
        HUMAN("人工");

        private final String label;

        ExecutorType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 添加日志
     */
    public void addLog(String message) {
        if (logs == null) {
            logs = new ArrayList<>();
        }
        String timestamp = LocalDateTime.now().toString();
        logs.add(String.format("[%s] %s", timestamp, message));
    }

    /**
     * 获取执行耗时
     */
    public Duration getDuration() {
        if (startTime == null) {
            return Duration.ZERO;
        }
        LocalDateTime end = endTime != null ? endTime : LocalDateTime.now();
        return Duration.between(startTime, end);
    }

    /**
     * 是否可以重试
     */
    public boolean canRetry() {
        return retryCount < maxRetries && status == TaskStatus.FAILED;
    }

    /**
     * 增加重试次数
     */
    public void incrementRetry() {
        this.retryCount++;
        this.status = TaskStatus.RETRYING;
    }

    /**
     * 设置输入参数
     */
    public void setInputParam(String key, Object value) {
        if (inputParams == null) {
            inputParams = new HashMap<>();
        }
        inputParams.put(key, value);
    }

    /**
     * 获取输入参数
     */
    @SuppressWarnings("unchecked")
    public <T> T getInputParam(String key) {
        if (inputParams == null) {
            return null;
        }
        return (T) inputParams.get(key);
    }

    /**
     * 标记开始执行
     */
    public void markStarted() {
        this.status = TaskStatus.RUNNING;
        this.startTime = LocalDateTime.now();
        addLog("任务开始执行");
    }

    /**
     * 标记执行成功
     */
    public void markSuccess(Object output) {
        this.status = TaskStatus.SUCCESS;
        this.endTime = LocalDateTime.now();
        if (this.result == null) {
            this.result = new TaskResult();
        }
        this.result.setSuccess(true);
        this.result.setOutput(output);
        addLog("任务执行成功，耗时: " + getDuration().toMillis() + "ms");
    }

    /**
     * 标记执行失败
     */
    public void markFailed(String errorMessage, Throwable error) {
        this.status = TaskStatus.FAILED;
        this.endTime = LocalDateTime.now();
        if (this.result == null) {
            this.result = new TaskResult();
        }
        this.result.setSuccess(false);
        this.result.setErrorMessage(errorMessage);
        if (error != null) {
            this.result.setErrorStack(getStackTrace(error));
        }
        addLog("任务执行失败: " + errorMessage);
    }

    /**
     * 标记跳过
     */
    public void markSkipped(String reason) {
        this.status = TaskStatus.SKIPPED;
        this.endTime = LocalDateTime.now();
        addLog("任务被跳过: " + reason);
    }

    private String getStackTrace(Throwable t) {
        StringBuilder sb = new StringBuilder();
        sb.append(t.toString()).append("\n");
        for (StackTraceElement e : t.getStackTrace()) {
            sb.append("\tat ").append(e.toString()).append("\n");
        }
        return sb.toString();
    }
}
