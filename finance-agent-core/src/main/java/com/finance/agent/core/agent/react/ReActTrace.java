package com.finance.agent.core.agent.react;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * ReAct 执行轨迹
 *
 * 记录智能体在 思考(Reason) -> 行动(Act) -> 观察(Observation) 循环中的完整轨迹
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReActTrace implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 当前步骤序号
     */
    private int stepNumber;

    /**
     * 步骤类型
     */
    private StepType stepType;

    /**
     * 思考内容（Reason）
     */
    private String thought;

    /**
     * 行动类型（使用的工具/调用的Agent）
     */
    private String action;

    /**
     * 行动参数
     */
    private Map<String, Object> actionInput;

    /**
     * 观察结果（Observation）
     */
    private String observation;

    /**
     * 是否成功
     */
    private boolean success;

    /**
     * 错误信息
     */
    private String error;

    /**
     * 步骤耗时（毫秒）
     */
    private long elapsedMs;

    /**
     * 步骤元数据
     */
    @Builder.Default
    private Map<String, Object> metadata = new java.util.HashMap<>();

    /**
     * 步骤类型枚举
     */
    public enum StepType {
        /**
         * 思考分析
         */
        THOUGHT("思考"),

        /**
         * 工具调用
         */
        ACTION("行动"),

        /**
         * 观察结果
         */
        OBSERVATION("观察"),

        /**
         * 最终答案
         */
        FINAL_ANSWER("结论"),

        /**
         * 自我反思
         */
        REFLECTION("反思"),

        /**
         * 计划修正
         */
        REVISE_PLAN("修正计划");

        private final String label;

        StepType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
