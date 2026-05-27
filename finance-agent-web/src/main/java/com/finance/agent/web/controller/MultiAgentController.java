package com.finance.agent.web.controller;

import com.finance.agent.api.dto.MultiAgentChatRequest;
import com.finance.agent.api.vo.MultiAgentChatResponse;
import com.finance.agent.common.result.Result;
import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.IntentDetector;
import com.finance.agent.core.agent.SessionData;
import com.finance.agent.core.agent.ThinkingChainCollector;
import com.finance.agent.service.agent.MultiAgentHarnessGateway;
import com.finance.agent.service.agent.MultiAgentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;
import java.util.concurrent.ExecutorService;

/**
 * Multi-agent chat controller.
 */
@Slf4j
@Tag(name = "Multi-Agent Chat", description = "Endpoints for multi-agent collaboration")
@RestController
@RequestMapping("/api/multi-agent")
@RequiredArgsConstructor
public class MultiAgentController {

    private final MultiAgentService multiAgentService;
    private final MultiAgentHarnessGateway harnessGateway;
    private final ThinkingChainCollector thinkingChainCollector;

    @Qualifier("sseExecutor")
    private final ExecutorService executor;

    @Operation(summary = "Chat", description = "Route user message to proper agent(s)")
    @PostMapping("/chat")
    public Result<MultiAgentChatResponse> chat(@RequestBody MultiAgentChatRequest request) {
        log.info("Received chat request: {}", request.getMessage());

        long startTime = System.currentTimeMillis();
        String sessionId = harnessGateway.resolveSessionId(request.getConversationId());
        MultiAgentChatResponse response = new MultiAgentChatResponse();
        response.setConversationId(sessionId);

        try {
            AgentCoordinator.CollaborationResult result = harnessGateway.execute(
                    sessionId,
                    request.getMessage(),
                    request.getAgentType()
            );
            response.setContent(result.getContent());
            response.setProcessedAgent(harnessGateway.resolveProcessedAgent());
            response.setThinkingSteps(result.getThinkingSteps());
            response.setFinished(true);
        } catch (Exception e) {
            log.error("Chat processing failed", e);
            response.setContent("抱歉，处理请求时出现错误: " + e.getMessage());
            response.setFinished(true);
        }

        response.setElapsedMs(System.currentTimeMillis() - startTime);
        return Result.success(response);
    }

    @Operation(summary = "Stream Chat (GET)", description = "SSE streaming chat")
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChat(
            @Parameter(description = "Conversation ID") @RequestParam(required = false) String conversationId,
            @Parameter(description = "User message") @RequestParam String message,
            @Parameter(description = "Agent type") @RequestParam(required = false) String agentType) {

        log.info("Received SSE GET request: {}", message);

        String sessionId = harnessGateway.resolveSessionId(conversationId);
        SseEmitterEmitter emitter = SseEmitterBuilder.create(sessionId, executor, thinkingChainCollector);

        executor.submit(() -> executeStreamTask(emitter, sessionId, message, agentType));
        return emitter.getEmitter();
    }

    @Operation(summary = "Stream Chat (POST)", description = "SSE streaming chat via POST")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamChatPost(@RequestBody MultiAgentChatRequest request) {
        log.info("Received SSE POST request: {}", request.getMessage());

        String sessionId = harnessGateway.resolveSessionId(request.getConversationId());
        SseEmitterEmitter emitter = SseEmitterBuilder.create(sessionId, executor, thinkingChainCollector);

        executor.submit(() -> executeStreamTask(emitter, sessionId, request.getMessage(), request.getAgentType()));
        return emitter.getEmitter();
    }

    @Operation(summary = "Collaborate", description = "Run specified agents collaboratively")
    @PostMapping("/collaborate")
    public Result<AgentCoordinator.CollaborationResult> collaborate(@RequestBody CollaborateRequest request) {
        log.info("Received collaborate request: agents={}, message={}", request.getAgents(), request.getMessage());

        try {
            String sessionId = harnessGateway.resolveSessionId(request.getConversationId());
            if (request.getAgents() != null && !request.getAgents().isEmpty()) {
                log.debug("agents={} is ignored. Unified intelligent routing is enabled.", request.getAgents());
            }
            AgentCoordinator.CollaborationResult result =
                    harnessGateway.execute(sessionId, request.getMessage(), null);
            return Result.success(result);
        } catch (Exception e) {
            log.error("Collaborate failed", e);
            return Result.error("Collaborate failed: " + e.getMessage());
        }
    }

    @Operation(summary = "Detect Intent", description = "Detect intent and suggested agent(s)")
    @PostMapping("/intent-detect")
    public Result<IntentDetector.IntentResult> detectIntent(@RequestBody IntentDetectRequest request) {
        log.info("Intent detect request: {}", request.getMessage());

        try {
            IntentDetector.IntentResult result = multiAgentService.detectIntent(request.getMessage());
            return Result.success(result);
        } catch (Exception e) {
            log.error("Intent detection failed", e);
            return Result.error("Intent detection failed: " + e.getMessage());
        }
    }

    @Operation(summary = "Get Session Context", description = "Get shared context for a conversation")
    @GetMapping("/context/{conversationId}")
    public Result<SessionData> getSessionContext(
            @Parameter(description = "Conversation ID") @PathVariable String conversationId) {
        try {
            return Result.success(multiAgentService.getSessionContext(conversationId));
        } catch (Exception e) {
            log.error("Get session context failed", e);
            return Result.error("Get session context failed: " + e.getMessage());
        }
    }

    @Operation(summary = "Clear Session", description = "Clear conversation memory")
    @DeleteMapping("/session/{conversationId}")
    public Result<Void> clearSession(
            @Parameter(description = "Conversation ID") @PathVariable String conversationId) {
        multiAgentService.clearMemory(conversationId);
        return Result.success();
    }

    @Operation(summary = "Stats", description = "System runtime stats")
    @GetMapping("/stats")
    public Result<Map<String, Object>> getStats() {
        return Result.success(multiAgentService.getStats());
    }

    @Operation(summary = "Direct Voucher Agent")
    @PostMapping("/voucher")
    public Result<MultiAgentChatResponse> chatVoucher(@RequestBody MultiAgentChatRequest request) {
        return chatWithAgent("voucher", request);
    }

    @Operation(summary = "Direct Report Agent")
    @PostMapping("/report")
    public Result<MultiAgentChatResponse> chatReport(@RequestBody MultiAgentChatRequest request) {
        return chatWithAgent("report", request);
    }

    @Operation(summary = "Direct Tax Agent")
    @PostMapping("/tax")
    public Result<MultiAgentChatResponse> chatTax(@RequestBody MultiAgentChatRequest request) {
        return chatWithAgent("tax", request);
    }

    @Operation(summary = "Direct Query Agent")
    @PostMapping("/query")
    public Result<MultiAgentChatResponse> chatQuery(@RequestBody MultiAgentChatRequest request) {
        return chatWithAgent("query", request);
    }

    @Operation(summary = "Direct Audit Agent")
    @PostMapping("/audit")
    public Result<MultiAgentChatResponse> chatAudit(@RequestBody MultiAgentChatRequest request) {
        return chatWithAgent("audit", request);
    }

    private void executeStreamTask(
            SseEmitterEmitter emitter, String sessionId, String message, String agentType) {
        try {
            emitter.sendSession(sessionId);

            long startTime = System.currentTimeMillis();
            // Coordinator mode: existing orchestration output
            AgentCoordinator.CollaborationResult result = harnessGateway.execute(sessionId, message, agentType);
            long elapsed = System.currentTimeMillis() - startTime;
            emitter.sendFinalResult(sessionId, result, elapsed);
            emitter.sendStreamEnd(sessionId);
            emitter.complete();

        } catch (Exception e) {
            log.error("Stream processing failed", e);
            emitter.sendError(sessionId, e);
        }
    }

    private Result<MultiAgentChatResponse> chatWithAgent(String agentType, MultiAgentChatRequest request) {
        log.info("Unified intelligent routing call (requested agentType={}): {}", agentType, request.getMessage());
        return executeAgentCall(agentType, request);
    }

    private Result<MultiAgentChatResponse> executeAgentCall(String agentType, MultiAgentChatRequest request) {

        long startTime = System.currentTimeMillis();
        String sessionId = harnessGateway.resolveSessionId(request.getConversationId());
        MultiAgentChatResponse response = new MultiAgentChatResponse();
        response.setConversationId(sessionId);
        response.setProcessedAgent(harnessGateway.resolveProcessedAgent());

        try {
            AgentCoordinator.CollaborationResult result =
                    harnessGateway.execute(sessionId, request.getMessage(), agentType);
            response.setContent(result.getContent());
            response.setThinkingSteps(result.getThinkingSteps());
            response.setFinished(true);
        } catch (Exception e) {
            log.error("Direct agent call failed: {}", agentType, e);
            response.setContent("Agent call failed: " + e.getMessage());
            response.setFinished(true);
        }

        response.setElapsedMs(System.currentTimeMillis() - startTime);
        return Result.success(response);
    }

    public static class CollaborateRequest {
        private String conversationId;
        private String message;
        private java.util.List<String> agents;

        public String getConversationId() {
            return conversationId;
        }

        public void setConversationId(String conversationId) {
            this.conversationId = conversationId;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public java.util.List<String> getAgents() {
            return agents;
        }

        public void setAgents(java.util.List<String> agents) {
            this.agents = agents;
        }
    }

    public static class IntentDetectRequest {
        private String message;

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
