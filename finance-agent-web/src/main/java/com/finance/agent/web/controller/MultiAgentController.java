package com.finance.agent.web.controller;

import com.finance.agent.api.dto.MultiAgentChatRequest;
import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.ThinkingChainCollector;
import com.finance.agent.service.agent.MultiAgentHarnessGateway;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * SSE entry point for supplier report query, analysis, and email delivery.
 */
@Slf4j
@Tag(name = "Supplier Report Chat", description = "Supplier report query, analysis, and email delivery")
@RestController
@RequestMapping("/api/multi-agent")
@RequiredArgsConstructor
public class MultiAgentController {

    private final MultiAgentHarnessGateway harnessGateway;
    private final ThinkingChainCollector thinkingChainCollector;
    private final Map<String, Future<?>> activeTasks = new ConcurrentHashMap<>();
    private final Map<String, SseEmitterEmitter> activeEmitters = new ConcurrentHashMap<>();
    private final Set<String> cancelledSessions = ConcurrentHashMap.newKeySet();

    @Qualifier("sseExecutor")
    private final ExecutorService executor;

    @Operation(summary = "Supplier Report Chat (POST)", description = "SSE streaming supplier report chat")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChatPost(@Valid @RequestBody MultiAgentChatRequest request) {
        log.info("Received SSE POST request: {}", request.getMessage());

        String sessionId = harnessGateway.resolveSessionId(request.getConversationId());
        SseEmitterEmitter emitter = SseEmitterBuilder.create(sessionId, thinkingChainCollector);
        stopSession(sessionId);
        cancelledSessions.remove(sessionId);
        activeEmitters.put(sessionId, emitter);

        AtomicReference<FutureTask<Void>> taskRef = new AtomicReference<>();
        FutureTask<Void> task = new FutureTask<>(() -> {
            executeStreamTask(taskRef.get(), emitter, sessionId, request.getMessage(), request.getAgentType());
            return null;
        });
        taskRef.set(task);
        activeTasks.put(sessionId, task);
        executor.submit(task);
        return emitter.getEmitter();
    }

    @Operation(summary = "Stop Stream", description = "Stop current SSE stream for a conversation")
    @PostMapping("/stop")
    public Map<String, Object> stopStream(@RequestBody Map<String, String> request) {
        String sessionId = request == null ? null : request.get("conversationId");
        if (sessionId == null || sessionId.isBlank()) {
            return Map.of("stopped", false, "reason", "missing_conversation_id");
        }
        boolean stopped = stopSession(sessionId);
        return Map.of("stopped", stopped, "conversationId", sessionId);
    }

    private void executeStreamTask(
            Future<?> task, SseEmitterEmitter emitter, String sessionId, String message, String agentType) {
        try {
            if (isCancelled(sessionId)) {
                return;
            }
            emitter.sendSession(sessionId);

            long startTime = System.currentTimeMillis();
            AgentCoordinator.CollaborationResult result = harnessGateway.execute(sessionId, message, agentType);
            if (isCancelled(sessionId)) {
                return;
            }
            long elapsed = System.currentTimeMillis() - startTime;
            emitter.sendFinalResult(sessionId, result, elapsed);
            emitter.sendStreamEnd(sessionId);
            emitter.complete();
        } catch (Exception e) {
            if (isCancelled(sessionId)) {
                log.info("Stream processing stopped by user: {}", sessionId);
                emitter.complete();
                return;
            }
            log.error("Stream processing failed", e);
            emitter.sendError(sessionId, e);
        } finally {
            activeTasks.remove(sessionId, task);
            activeEmitters.remove(sessionId, emitter);
            cancelledSessions.remove(sessionId);
        }
    }

    private boolean stopSession(String sessionId) {
        cancelledSessions.add(sessionId);
        boolean stopped = false;
        Future<?> task = activeTasks.remove(sessionId);
        if (task != null) {
            stopped = task.cancel(true);
        }
        SseEmitterEmitter emitter = activeEmitters.remove(sessionId);
        if (emitter != null) {
            emitter.complete();
            stopped = true;
        }
        return stopped;
    }

    private boolean isCancelled(String sessionId) {
        return cancelledSessions.contains(sessionId) || Thread.currentThread().isInterrupted();
    }
}
