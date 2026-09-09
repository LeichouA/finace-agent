package com.finance.agent.service.agent;

import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.AgentRegistry;
import com.finance.agent.core.agent.AgentType;
import com.finance.agent.core.agent.TaskResult;
import com.finance.agent.core.agent.VendorAnalysisAgent;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;

/**
 * Supplier report query, analysis, and email delivery entry point.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiAgentService {

    private final VendorAnalysisAgent vendorAnalysisAgent;
    private final AgentRegistry agentRegistry;

    @PostConstruct
    public void init() {
        agentRegistry.register(
                AgentType.VENDOR,
                "Vendor Agent",
                "Supplier report query, analysis, and email delivery",
                vendorAnalysisAgent::execute
        );
        log.info("Supplier analysis agent initialized");
    }

    public AgentCoordinator.CollaborationResult chatWithThinkingChain(String sessionId, String userMessage) {
        String safeSessionId = sessionId;
        if (safeSessionId == null || safeSessionId.isEmpty()) {
            safeSessionId = UUID.randomUUID().toString();
        }

        log.info("Received stream chat request. sessionId={}, message={}", safeSessionId, userMessage);

        try {
            long start = System.currentTimeMillis();
            String content = vendorAnalysisAgent.execute(safeSessionId, userMessage);
            long elapsed = System.currentTimeMillis() - start;
            TaskResult taskResult = TaskResult.success(
                    UUID.randomUUID().toString(), AgentType.VENDOR, content, elapsed);
            return new AgentCoordinator.CollaborationResult(
                    true,
                    content,
                    Collections.singletonList(taskResult),
                    Map.of("processedAgent", AgentType.VENDOR.getCode(), "scope", "supplier-report-analysis-email"),
                    elapsed
            );
        } catch (Exception e) {
            log.error("Stream chat failed", e);
            return AgentCoordinator.CollaborationResult.failure(
                    "Processing failed: " + e.getMessage(),
                    Collections.emptyList()
            );
        }
    }

}
