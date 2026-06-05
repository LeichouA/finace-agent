package com.finance.agent.service.agent;

import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.AgentRegistry;
import com.finance.agent.core.agent.AgentType;
import com.finance.agent.core.agent.AuditAgent;
import com.finance.agent.core.agent.QueryAgent;
import com.finance.agent.core.agent.ReportAgent;
import com.finance.agent.core.agent.RouterAgent;
import com.finance.agent.core.agent.TaxAgent;
import com.finance.agent.core.agent.VendorAnalysisAgent;
import com.finance.agent.core.agent.VoucherAgent;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.UUID;

/**
 * Registers agents and delegates chat requests to the coordinator.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MultiAgentService {

    private final VoucherAgent voucherAgent;
    private final ReportAgent reportAgent;
    private final TaxAgent taxAgent;
    private final QueryAgent queryAgent;
    private final AuditAgent auditAgent;
    private final VendorAnalysisAgent vendorAnalysisAgent;
    private final RouterAgent routerAgent;

    private final AgentRegistry agentRegistry;
    private final AgentCoordinator agentCoordinator;

    @PostConstruct
    public void init() {
        log.info("========== Initializing multi-agent system ==========");
        registerAgentsToRegistry();
        log.info("========== Multi-agent system initialized ==========");
        log.info("Registered agents count: {}", agentRegistry.getRegisteredCount());
    }

    public AgentCoordinator.CollaborationResult chatWithThinkingChain(String sessionId, String userMessage) {
        String safeSessionId = sessionId;
        if (safeSessionId == null || safeSessionId.isEmpty()) {
            safeSessionId = UUID.randomUUID().toString();
        }

        log.info("Received stream chat request. sessionId={}, message={}", safeSessionId, userMessage);

        try {
            AgentCoordinator.CollaborationResult result = agentCoordinator.collaborate(safeSessionId, userMessage);
            log.info("Stream chat completed. success={}, elapsedMs={}, tasks={}",
                    result.isSuccess(), result.getTotalElapsedMs(), result.getTaskResults().size());
            return result;
        } catch (Exception e) {
            log.error("Stream chat failed", e);
            return AgentCoordinator.CollaborationResult.failure(
                    "Processing failed: " + e.getMessage(),
                    Collections.emptyList()
            );
        }
    }

    private void registerAgentsToRegistry() {
        log.info("Registering agents to registry");

        agentRegistry.register(
                AgentType.VOUCHER,
                "Voucher Agent",
                "Voucher generation and accounting entry handling",
                (sessionId, request) -> voucherAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.REPORT,
                "Report Agent",
                "Financial report generation and analysis",
                (sessionId, request) -> reportAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.TAX,
                "Tax Agent",
                "Tax calculation, planning and risk warning",
                (sessionId, request) -> taxAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.QUERY,
                "Query Agent",
                "Accounting query and data analysis",
                (sessionId, request) -> queryAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.AUDIT,
                "Audit Agent",
                "Compliance auditing and risk identification",
                (sessionId, request) -> auditAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.VENDOR,
                "Vendor Agent",
                "Vendor sales and gross profit analysis",
                (sessionId, request) -> vendorAnalysisAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.ROUTER,
                "Router Agent",
                "Routing and intent dispatch",
                (sessionId, request) -> routerAgent.route(sessionId, request)
        );

        log.info("Agent registration completed");
    }
}
