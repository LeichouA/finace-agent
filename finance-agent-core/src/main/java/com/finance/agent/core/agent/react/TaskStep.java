package com.finance.agent.core.agent.react;

import lombok.Data;

/**
 * 任务步骤
 */
@Data
public class TaskStep {

    /**
     * 步骤序号
     */
    private int stepNumber;

    /**
     * 步骤标题
     */
    private String title;

    /**
     * 步骤描述
     */
    private String description;

    /**
     * 要执行的动作/工具
     */
    private String action;

    /**
     * 期望输出
     */
    private String expectedOutput;

    /**
     * 是否可以并行执行
     */
    private boolean parallel;

    /**
     * 信心指数（ToT 分支）
     */
    private double confidence;

    /**
     * 优先级（ToT 分支）
     */
    private int priority;

    /**
     * 执行结果
     */
    private String result;

    /**
     * 是否执行成功
     */
    private boolean executed;

    /**
     * 执行耗时
     */
    private long elapsedMs;
}
