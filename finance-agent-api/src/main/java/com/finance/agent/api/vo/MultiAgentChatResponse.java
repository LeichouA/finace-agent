package com.finance.agent.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 多 Agent 对话响应
 */
@Data
@Schema(description = "多 Agent 对话响应")
public class MultiAgentChatResponse {

    @Schema(description = "会话ID")
    private String conversationId;

    @Schema(description = "AI 回复内容")
    private String content;

    @Schema(description = "处理的 Agent 类型")
    private String processedAgent;

    @Schema(description = "是否处理完成")
    private boolean finished;

    @Schema(description = "处理耗时(毫秒)")
    private long elapsedMs;

    @Schema(description = "思考链步骤")
    private List<ThinkingStep> thinkingSteps;

    /**
     * 思考链步骤
     */
    @Data
    @Schema(description = "思考链步骤")
    public static class ThinkingStep {
        
        @Schema(description = "步骤序号")
        private int step;
        
        @Schema(description = "步骤类型: intent_analysis, agent_selection, tool_execution, result_aggregation")
        private String type;
        
        @Schema(description = "步骤标题")
        private String title;
        
        @Schema(description = "步骤描述/内容")
        private String content;
        
        @Schema(description = "执行状态: pending, running, success, error")
        private String status;
        
        @Schema(description = "耗时(毫秒)")
        private long elapsedMs;
        
        @Schema(description = "额外数据")
        private Object metadata;
    }
}
