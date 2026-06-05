package com.finance.agent.service.agent;

import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.service.reasoning.FinanceReasoningRuntime;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Harness gateway for request routing and execution policy.
 * Keeps controller thin and centralizes multi-agent runtime decisions.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiAgentHarnessGateway {

    private final MultiAgentService multiAgentService;
    private final FinanceReasoningRuntime financeReasoningRuntime;

    public String resolveSessionId(String conversationId) {
        if (conversationId == null || conversationId.isBlank()) {
            return UUID.randomUUID().toString();
        }
        return conversationId;
    }

    public AgentCoordinator.CollaborationResult execute(String sessionId, String message, String agentType) {
        if (agentType != null && !agentType.isBlank()) {
            log.debug("agentType '{}' is ignored. Unified intelligent routing is enabled.", agentType);
        }
        var reasoningResult = financeReasoningRuntime.tryHandle(sessionId, message);
        if (reasoningResult.isPresent()) {
            return reasoningResult.get();
        }
        return multiAgentService.chatWithThinkingChain(sessionId, message);
    }
}
