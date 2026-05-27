package com.finance.agent.web.controller;

import com.finance.agent.api.vo.ThinkingChainEvent;
import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.ThinkingChainCollector;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;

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
        sendFinalResult(sessionId, result.getContent(), result.isSuccess() ? "coordinator" : "error", elapsed);
    }

    void sendFinalResult(String sessionId, String content, String processedAgent, long elapsed)
            throws IOException {
        ThinkingChainEvent event = ThinkingChainEvent.finalResult(sessionId, content, processedAgent, elapsed);
        emitter.send(SseEmitter.event().name("final_result").data(event));
    }

    void sendContentDelta(String sessionId, String delta, String processedAgent) throws IOException {
        emitter.send(SseEmitter.event()
                .name("content_delta")
                .data(Map.of(
                        "conversationId", sessionId,
                        "delta", delta,
                        "processedAgent", processedAgent == null ? "coordinator" : processedAgent
                )));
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
