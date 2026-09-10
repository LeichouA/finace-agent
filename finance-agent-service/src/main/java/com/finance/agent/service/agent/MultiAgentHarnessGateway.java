package com.finance.agent.service.agent;

import com.finance.agent.core.agent.AgentCoordinator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * Gateway for supplier report query, analysis, and email delivery.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiAgentHarnessGateway {

    private final MultiAgentService multiAgentService;

    public AgentCoordinator.CollaborationResult execute(String sessionId, String message, String agentType) {
        if (agentType != null && !agentType.isBlank() && !"vendor".equalsIgnoreCase(agentType)) {
            log.debug("agentType '{}' is ignored. Only supplier report analysis is enabled.", agentType);
        }
        return multiAgentService.chatWithThinkingChain(sessionId, message);
    }
}
