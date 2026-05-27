package com.finance.agent.core.agent.react;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 任务执行计划
 *
 * 由任务分解引擎生成，描述如何将复杂问题拆解为可执行步骤
 */
@Data
public class TaskPlan {

    /**
     * 原始问题
     */
    private String originalQuestion;

    /**
     * 分解策略：CoT 或 ToT
     */
    private String strategy;

    /**
     * 执行步骤列表
     */
    private List<TaskStep> steps = new ArrayList<>();

    /**
     * 综合说明（ToT 模式下如何使用各分支结果）
     */
    private String synthesis;

    /**
     * 当前执行到第几步
     */
    private int currentStepIndex = 0;

    /**
     * 是否还有下一步
     */
    public boolean hasNext() {
        return currentStepIndex < steps.size();
    }

    /**
     * 获取下一步
     */
    public TaskStep nextStep() {
        if (hasNext()) {
            return steps.get(currentStepIndex++);
        }
        return null;
    }

    /**
     * 获取当前步骤
     */
    public TaskStep getCurrentStep() {
        if (currentStepIndex < steps.size()) {
            return steps.get(currentStepIndex);
        }
        return null;
    }

    /**
     * 获取所有可并行执行的步骤
     */
    public List<TaskStep> getParallelSteps() {
        return steps.stream()
                .filter(TaskStep::isParallel)
                .toList();
    }

    /**
     * 获取所有顺序执行的步骤
     */
    public List<TaskStep> getSequentialSteps() {
        return steps.stream()
                .filter(step -> !step.isParallel())
                .toList();
    }

    /**
     * 重置执行进度
     */
    public void reset() {
        currentStepIndex = 0;
    }

    /**
     * 生成计划摘要
     */
    public String generateSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("## 执行计划\n\n");
        sb.append("**策略**: ").append(strategy).append("\n");
        sb.append("**步骤数**: ").append(steps.size()).append("\n\n");

        for (TaskStep step : steps) {
            String icon = step.isParallel() ? "⚡" : "➡️";
            sb.append(String.format("%s **步骤 %d**: %s\n", icon, step.getStepNumber(), step.getTitle()));
            if (step.getDescription() != null && !step.getDescription().isEmpty()) {
                sb.append("   ").append(step.getDescription()).append("\n");
            }
        }

        if (synthesis != null && !synthesis.isEmpty()) {
            sb.append("\n**综合说明**:\n").append(synthesis).append("\n");
        }

        return sb.toString();
    }
}
