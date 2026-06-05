package com.finance.agent.api.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * Event payload emitted through the SSE stream.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ThinkingChainEvent {

    public enum EventType {
        STEP_START,
        STEP_COMPLETE,
        STEP_ERROR,
        INTENT_DETECTED,
        PLAN_CREATED,
        TOOL_STARTED,
        TOOL_FINISHED,
        DATA_VALIDATED,
        FINAL_RESULT,
        STREAM_END
    }

    private EventType eventType;
    private String conversationId;
    private ThinkingStep step;
    private String content;
    private String processedAgent;
    private Long elapsedMs;
    private String errorMessage;
    private List<AnalysisEvidence> evidence;
    private String riskLevel;
    private Boolean needHumanReview;
    private Map<String, Object> metadata;

    public static ThinkingChainEvent stepStart(String conversationId, ThinkingStep step) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.STEP_START)
                .conversationId(conversationId)
                .step(step)
                .build();
    }

    public static ThinkingChainEvent stepComplete(String conversationId, ThinkingStep step) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.STEP_COMPLETE)
                .conversationId(conversationId)
                .step(step)
                .build();
    }

    public static ThinkingChainEvent stepError(String conversationId, int stepNumber, String errorMessage) {
        ThinkingStep step = new ThinkingStep();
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

    public static ThinkingChainEvent finalResult(String conversationId, String content, String processedAgent,
                                                 Long elapsedMs) {
        return finalResult(conversationId, content, processedAgent, elapsedMs, null, null, null, null);
    }

    public static ThinkingChainEvent finalResult(String conversationId, String content, String processedAgent,
                                                 Long elapsedMs, List<AnalysisEvidence> evidence,
                                                 String riskLevel, Boolean needHumanReview,
                                                 Map<String, Object> metadata) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.FINAL_RESULT)
                .conversationId(conversationId)
                .content(content)
                .processedAgent(processedAgent)
                .elapsedMs(elapsedMs)
                .evidence(evidence)
                .riskLevel(riskLevel)
                .needHumanReview(needHumanReview)
                .metadata(metadata)
                .build();
    }

    public static ThinkingChainEvent streamEnd(String conversationId) {
        return ThinkingChainEvent.builder()
                .eventType(EventType.STREAM_END)
                .conversationId(conversationId)
                .build();
    }
}
