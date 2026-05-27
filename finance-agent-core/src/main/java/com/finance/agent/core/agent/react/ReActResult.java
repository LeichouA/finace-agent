package com.finance.agent.core.agent.react;

import lombok.Data;
import lombok.Builder;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * ReAct 执行结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReActResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 原始问题
     */
    private String question;

    /**
     * 最终答案
     */
    private String finalAnswer;

    /**
     * 执行轨迹
     */
    @Builder.Default
    private List<ReActTrace> traces = new java.util.ArrayList<>();

    /**
     * 是否成功得出结论
     */
    private boolean success;

    /**
     * 失败原因
     */
    private String reason;

    /**
     * 开始时间
     */
    private long startTime;

    /**
     * 结束时间
     */
    private long endTime;

    /**
     * 总耗时（毫秒）
     */
    private long totalElapsedMs;

    /**
     * 使用的工具调用次数
     */
    private int toolCallCount;

    /**
     * 思考步数
     */
    private int thoughtCount;

    /**
     * 格式化后的 Markdown 报告
     */
    private String markdownReport;

    /**
     * 生成 Markdown 报告
     */
    public String generateMarkdownReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("## ReAct 执行报告\n\n");
        sb.append("**问题**: ").append(question).append("\n\n");
        sb.append("**状态**: ").append(success ? "成功" : "未完成").append("\n");
        sb.append("**耗时**: ").append(totalElapsedMs).append("ms\n");
        sb.append("**思考步数**: ").append(thoughtCount).append("\n");
        sb.append("**工具调用**: ").append(toolCallCount).append(" 次\n\n");

        sb.append("### 执行轨迹\n\n");
        for (ReActTrace trace : traces) {
            switch (trace.getStepType()) {
                case THOUGHT -> sb.append("💭 **Thought**: ").append(trace.getThought()).append("\n\n");
                case ACTION -> sb.append("🔧 **Action**: `").append(trace.getAction()).append("`\n\n");
                case OBSERVATION -> sb.append("👁️ **Observation**:\n```\n").append(trace.getObservation()).append("\n```\n\n");
                case FINAL_ANSWER -> sb.append("✅ **Final Answer**:\n\n").append(trace.getThought()).append("\n\n");
                case REFLECTION -> sb.append("🔍 **Reflection**: ").append(trace.getThought()).append("\n\n");
                case REVISE_PLAN -> sb.append("🔄 **Revised Plan**: ").append(trace.getThought()).append("\n\n");
            }
        }

        if (finalAnswer != null) {
            sb.append("### 最终结论\n\n").append(finalAnswer).append("\n");
        }

        return sb.toString();
    }
}
