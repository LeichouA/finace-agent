package com.finance.agent.web.controller;

import com.finance.agent.api.dto.MultiAgentChatRequest;
import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.ThinkingChainCollector;
import com.finance.agent.core.security.TenantContextHolder;
import com.finance.agent.core.security.TenantExecutionContext;
import com.finance.agent.service.agent.MultiAgentHarnessGateway;
import com.finance.agent.service.memory.ConversationAuthorizationService;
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
    private final ConversationAuthorizationService conversationAuthorizationService;
    private final Map<RunKey, Future<?>> activeTasks = new ConcurrentHashMap<>();
    private final Map<RunKey, SseEmitterEmitter> activeEmitters = new ConcurrentHashMap<>();
    private final Set<RunKey> cancelledSessions = ConcurrentHashMap.newKeySet();

    @Qualifier("sseExecutor")
    private final ExecutorService executor;

    @Operation(summary = "Supplier Report Chat (POST)", description = "SSE streaming supplier report chat")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChatPost(@Valid @RequestBody MultiAgentChatRequest request) {
        log.info("Received SSE POST request: {}", request.getMessage());

        TenantExecutionContext tenantContext = TenantContextHolder.requireContext();
        String sessionId = conversationAuthorizationService.resolveForChat(
                tenantContext, request.getConversationId());
        RunKey runKey = new RunKey(tenantContext.tenantId(), sessionId);
        SseEmitterEmitter emitter = SseEmitterBuilder.create(sessionId, thinkingChainCollector);
        stopSession(runKey);
        cancelledSessions.remove(runKey);
        activeEmitters.put(runKey, emitter);

        AtomicReference<FutureTask<Void>> taskRef = new AtomicReference<>();
        FutureTask<Void> task = new FutureTask<>(() -> {
            executeStreamTask(
                    tenantContext, taskRef.get(), emitter, runKey,
                    sessionId, request.getMessage(), request.getAgentType());
            return null;
        });
        taskRef.set(task);
        activeTasks.put(runKey, task);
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
        TenantExecutionContext tenantContext = TenantContextHolder.requireContext();
        conversationAuthorizationService.requireCancel(tenantContext, sessionId);
        boolean stopped = stopSession(new RunKey(tenantContext.tenantId(), sessionId));
        return Map.of("stopped", stopped, "conversationId", sessionId);
    }

    private void executeStreamTask(
            TenantExecutionContext tenantContext,
            Future<?> task,
            SseEmitterEmitter emitter,
            RunKey runKey,
            String sessionId,
            String message,
            String agentType) {
        try (TenantContextHolder.Scope ignored = TenantContextHolder.install(tenantContext)) {
            if (isCancelled(runKey)) {
                return;
            }
            emitter.sendSession(sessionId);

            long startTime = System.currentTimeMillis();
            AgentCoordinator.CollaborationResult result = harnessGateway.execute(sessionId, message, agentType);
            if (isCancelled(runKey)) {
                return;
            }
            long elapsed = System.currentTimeMillis() - startTime;
            emitter.sendFinalResult(sessionId, result, elapsed);
            emitter.sendStreamEnd(sessionId);
            emitter.complete();
        } catch (Exception e) {
            if (isCancelled(runKey)) {
                log.info("Stream processing stopped by user: {}", sessionId);
                emitter.complete();
                return;
            }
            log.error("Stream processing failed", e);
            emitter.sendError(sessionId, e);
        } finally {
            activeTasks.remove(runKey, task);
            activeEmitters.remove(runKey, emitter);
            cancelledSessions.remove(runKey);
        }
    }

    private boolean stopSession(RunKey runKey) {
        cancelledSessions.add(runKey);
        boolean stopped = false;
        Future<?> task = activeTasks.remove(runKey);
        if (task != null) {
            stopped = task.cancel(true);
        }
        SseEmitterEmitter emitter = activeEmitters.remove(runKey);
        if (emitter != null) {
            emitter.complete();
            stopped = true;
        }
        return stopped;
    }

    private boolean isCancelled(RunKey runKey) {
        return cancelledSessions.contains(runKey) || Thread.currentThread().isInterrupted();
    }

    /** Prevents equal conversation identifiers from colliding across tenants in this JVM. */
    private record RunKey(long tenantId, String conversationId) {
    }
}
