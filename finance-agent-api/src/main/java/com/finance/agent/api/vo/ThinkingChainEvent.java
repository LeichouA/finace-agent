package com.finance.agent.api.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 思考链事件 - 用于 SSE 流式推送
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThinkingChainEvent {

    /**
     * 事件类型
     */
    public enum EventType {
        /**
         * 思考步骤开始
         */
        STEP_START,
        /**
         * 思考步骤完成
         */
        STEP_COMPLETE,
        /**
         * 思考步骤失败
         */
        STEP_ERROR,
        /**
         * 最终结果
         */
        FINAL_RESULT,
        /**
         * 流结束
         */
        STREAM_END
    }

    /**
     * 事件类型
     */
    private EventType eventType;

    /**
     * 会话ID
     */
    private String conversationId;

    /**
     * 步骤数据（当事件类型为 STEP_* 时）
     */
    private MultiAgentChatResponse.ThinkingStep step;

    /**
     * 最终内容（当事件类型为 FINAL_RESULT 时）
     */
    private String content;

    /**
     * 处理的 Agent 类型
     */
    private String processedAgent;

    /**
     * 总耗时
     */
    private Long elapsedMs;

    /**
     * 错误信息
     */
    private String errorMessage;

    // ========== 静态工厂方法 ==========

    public static ThinkingChainEvent stepStart(String conversationId, MultiAgentChatResponse.ThinkingStep step) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.STEP_START)
                .conversationId(conversationId)
                .step(step)
                .build();
    }

    public static ThinkingChainEvent stepComplete(String conversationId, MultiAgentChatResponse.ThinkingStep step) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.STEP_COMPLETE)
                .conversationId(conversationId)
                .step(step)
                .build();
    }

    public static ThinkingChainEvent stepError(String conversationId, int stepNumber, String errorMessage) {
        MultiAgentChatResponse.ThinkingStep step = new MultiAgentChatResponse.ThinkingStep();
        step.setStep(stepNumber);
        step.setStatus("error");
        step.setContent(errorMessage);
        
        return ThinkingChainEvent.builder()
                .eventType(EventType.STEP_ERROR)
                .conversationId(conversationId)
                .step(step)
                .errorMessage(errorMessage)
                .build();
    }

    public static ThinkingChainEvent finalResult(String conversationId, String content, String processedAgent, Long elapsedMs) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.FINAL_RESULT)
                .conversationId(conversationId)
                .content(content)
                .processedAgent(processedAgent)
                .elapsedMs(elapsedMs)
                .build();
    }

    public static ThinkingChainEvent streamEnd(String conversationId) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.STREAM_END)
                .conversationId(conversationId)
                .build();
    }
}
