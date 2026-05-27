package com.finance.agent.core.reflection;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 反思结果
 *
 * Agent 对自身输出的审查评估结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReflectionResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 是否通过反思检查
     */
    private boolean passed;

    /**
     * 综合评分 (0-100)
     */
    private int score;

    /**
     * 反思轮次（第几次反思）
     */
    private int round;

    /**
     * 发现的问题列表
     */
    @Builder.Default
    private List<Issue> issues = new ArrayList<>();

    /**
     * 改进建议
     */
    private String suggestion;

    /**
     * 修正后的输出（如果反思产生了改进版本）
     */
    private String revisedOutput;

    /**
     * 反思的原始输出
     */
    private String originalOutput;

    /**
     * 反思耗时(ms)
     */
    private long elapsedMs;

    /**
     * 问题项
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Issue implements Serializable {

        private static final long serialVersionUID = 1L;

        /**
         * 严重程度
         */
        private Severity severity;

        /**
         * 问题分类
         */
        private String category;

        /**
         * 问题描述
         */
        private String description;

        /**
         * 修正建议
         */
        private String fix;
    }

    /**
     * 严重程度
     */
    public enum Severity {
        /**
         * 严重 - 必须修正
         */
        CRITICAL("严重"),

        /**
         * 警告 - 建议修正
         */
        WARNING("警告"),

        /**
         * 提示 - 可以改进
         */
        INFO("提示");

        private final String label;

        Severity(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 是否有严重问题
     */
    public boolean hasCriticalIssues() {
        return issues.stream().anyMatch(i -> i.getSeverity() == Severity.CRITICAL);
    }

    /**
     * 获取各级别问题数量
     */
    public long countBySeverity(Severity severity) {
        return issues.stream().filter(i -> i.getSeverity() == severity).count();
    }
}
