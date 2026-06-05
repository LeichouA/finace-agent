package com.finance.agent.web.controller;

import com.finance.agent.api.vo.AnalysisEvidence;
import com.finance.agent.api.vo.ThinkingChainEvent;
import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.AgentType;
import com.finance.agent.core.agent.TaskResult;
import com.finance.agent.core.agent.ThinkingChainCollector;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * SSE emitter wrapper.
 */
@Slf4j
class SseEmitterEmitter {

    private final SseEmitter emitter;
    private final String sessionId;
    private final ThinkingChainCollector.ThinkingChainListener listener;
    private final ThinkingChainCollector collector;

    SseEmitterEmitter(SseEmitter emitter, String sessionId, ThinkingChainCollector collector) {
        this.emitter = emitter;
        this.sessionId = sessionId;
        this.collector = collector;
        this.listener = buildListener(emitter);
    }

    SseEmitter getEmitter() {
        return emitter;
    }

    void sendSession(String sessionId) throws IOException {
        emitter.send(SseEmitter.event()
                .name("session")
                .data(Map.of("conversationId", sessionId)));
    }

    void sendFinalResult(String sessionId, AgentCoordinator.CollaborationResult result, long elapsed)
            throws IOException {
        String processedAgent = resolveProcessedAgent(result);
        Map<String, Object> metadata = buildMetadata(result);
        ThinkingChainEvent event = ThinkingChainEvent.finalResult(
                sessionId,
                result.getContent(),
                processedAgent,
                elapsed,
                buildEvidence(result),
                resolveRiskLevel(result, metadata),
                resolveNeedHumanReview(result, metadata),
                metadata
        );
        emitter.send(SseEmitter.event().name("final_result").data(event));
    }

    private Map<String, Object> buildMetadata(AgentCoordinator.CollaborationResult result) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        if (result != null && result.getMetadata() != null) {
            metadata.putAll(result.getMetadata());
        }
        metadata.put("taskCount", result == null || result.getTaskResults() == null ? 0 : result.getTaskResults().size());
        metadata.put("success", result != null && result.isSuccess());
        return metadata;
    }

    private String resolveRiskLevel(AgentCoordinator.CollaborationResult result, Map<String, Object> metadata) {
        Object riskLevel = metadata.get("riskLevel");
        if (riskLevel != null && !String.valueOf(riskLevel).isBlank()) {
            return String.valueOf(riskLevel);
        }
        return result != null && result.isSuccess() ? "LOW" : "MEDIUM";
    }

    private Boolean resolveNeedHumanReview(AgentCoordinator.CollaborationResult result, Map<String, Object> metadata) {
        Object review = metadata.get("needHumanReview");
        if (review instanceof Boolean bool) {
            return bool;
        }
        if (review != null) {
            return Boolean.parseBoolean(String.valueOf(review));
        }
        return result == null || !result.isSuccess();
    }

    private String resolveProcessedAgent(AgentCoordinator.CollaborationResult result) {
        if (result == null || result.getTaskResults() == null || result.getTaskResults().isEmpty()) {
            return "coordinator";
        }
        return result.getTaskResults().stream()
                .map(TaskResult::getAgentType)
                .filter(Objects::nonNull)
                .map(AgentType::getCode)
                .findFirst()
                .orElse("coordinator");
    }

    private List<AnalysisEvidence> buildEvidence(AgentCoordinator.CollaborationResult result) {
        if (result == null || result.getTaskResults() == null) {
            return List.of();
        }
        return result.getTaskResults().stream()
                .filter(Objects::nonNull)
                .flatMap(task -> taskEvidence(task).stream())
                .toList();
    }

    private List<AnalysisEvidence> taskEvidence(TaskResult task) {
        Object evidence = task.getExtractedData() == null ? null : task.getExtractedData().get("evidence");
        if (evidence instanceof List<?> list) {
            List<AnalysisEvidence> typed = list.stream()
                    .filter(AnalysisEvidence.class::isInstance)
                    .map(AnalysisEvidence.class::cast)
                    .toList();
            if (!typed.isEmpty()) {
                return typed;
            }
        }
        return List.of(AnalysisEvidence.builder()
                .source("agent:" + (task.getAgentType() == null ? "unknown" : task.getAgentType().getCode()))
                .tool(task.getAgentType() == null ? null : task.getAgentType().getCode())
                .summary(task.isSuccess() ? "Agent task completed" : task.getErrorMessage())
                .metadata(Map.of(
                        "taskId", task.getTaskId() == null ? "" : task.getTaskId(),
                        "status", task.getStatus() == null ? "" : task.getStatus().name(),
                        "elapsedMs", task.getElapsedMs()
                ))
                .build());
    }

    void sendStreamEnd(String sessionId) throws IOException {
        emitter.send(SseEmitter.event()
                .name("stream_end")
                .data(ThinkingChainEvent.streamEnd(sessionId)));
    }

    void sendError(String sessionId, Exception e) {
        try {
            ThinkingChainEvent errorEvent = ThinkingChainEvent.builder()
                    .eventType(ThinkingChainEvent.EventType.STEP_ERROR)
                    .conversationId(sessionId)
                    .errorMessage(e.getMessage())
                    .build();
            emitter.send(SseEmitter.event().name("error").data(errorEvent));
        } catch (IOException ioException) {
            log.error("Send SSE error event failed", ioException);
        }
        emitter.completeWithError(e);
    }

    void complete() {
        emitter.complete();
    }

    private ThinkingChainCollector.ThinkingChainListener buildListener(SseEmitter emitter) {
        return event -> {
            try {
                emitter.send(SseEmitter.event()
                        .name(event.getEventType().name().toLowerCase())
                        .data(event));

                if (event.getEventType() == ThinkingChainEvent.EventType.STREAM_END) {
                    emitter.complete();
                }
            } catch (IOException e) {
                log.error("Send SSE event failed", e);
                emitter.completeWithError(e);
            }
        };
    }

    void registerListener() {
        collector.addListener(sessionId, listener);
    }

    void unregisterListener() {
        collector.removeListener(sessionId, listener);
    }
}
