package com.finance.agent.service.agent;

import com.finance.agent.core.agent.AgentCoordinator;
import com.finance.agent.core.agent.AgentMonitor;
import com.finance.agent.core.agent.AgentRegistry;
import com.finance.agent.core.agent.AgentType;
import com.finance.agent.core.agent.AuditAgent;
import com.finance.agent.core.agent.BaseAgent;
import com.finance.agent.core.agent.IntentDetector;
import com.finance.agent.core.agent.QueryAgent;
import com.finance.agent.core.agent.ReportAgent;
import com.finance.agent.core.agent.RouterAgent;
import com.finance.agent.core.agent.SessionData;
import com.finance.agent.core.agent.SessionManager;
import com.finance.agent.core.agent.TaxAgent;
import com.finance.agent.core.agent.VendorAnalysisAgent;
import com.finance.agent.core.agent.VoucherAgent;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Multi-agent orchestration service.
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
    private final SessionManager sessionManager;
    private final IntentDetector intentDetector;
    private final AgentMonitor agentMonitor;

    @PostConstruct
    public void init() {
        log.info("========== Initializing multi-agent system ==========");
        registerAgentsToRegistry();
        log.info("========== Multi-agent system initialized ==========");
        log.info("Registered agents count: {}", agentRegistry.getRegisteredCount());
    }

    private void registerAgentsToRegistry() {
        log.info("Registering agents to registry");

        agentRegistry.register(
                AgentType.VOUCHER,
                "小证",
                "Voucher generation and accounting entry handling",
                (sessionId, request) -> voucherAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.REPORT,
                "小表",
                "Financial report generation and analysis",
                (sessionId, request) -> reportAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.TAX,
                "小税",
                "Tax calculation, planning and risk warning",
                (sessionId, request) -> taxAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.QUERY,
                "小查",
                "Accounting query and data analysis",
                (sessionId, request) -> queryAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.AUDIT,
                "小审",
                "Compliance auditing and risk identification",
                (sessionId, request) -> auditAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.VENDOR,
                "小供",
                "Vendor sales and gross profit analysis",
                (sessionId, request) -> vendorAnalysisAgent.execute(sessionId, request)
        );

        agentRegistry.register(
                AgentType.ROUTER,
                "小财",
                "Routing and intent dispatch",
                (sessionId, request) -> routerAgent.route(sessionId, request)
        );

        log.info("Agent registration completed");
    }

    public String chat(String sessionId, String userMessage) {
        AgentCoordinator.CollaborationResult result = chatWithThinkingChain(sessionId, userMessage);
        if (result.isSuccess()) {
            return result.getContent();
        }
        return "处理失败: " + result.getContent();
    }

    public AgentCoordinator.CollaborationResult chatWithThinkingChain(String sessionId, String userMessage) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }

        log.info("Received request. sessionId={}, message={}", sessionId, userMessage);

        try {
            AgentCoordinator.CollaborationResult result = agentCoordinator.collaborate(sessionId, userMessage);
            log.info("Request completed. success={}, elapsedMs={}, tasks={}",
                    result.isSuccess(), result.getTotalElapsedMs(), result.getTaskResults().size());
            return result;
        } catch (Exception e) {
            log.error("Request failed", e);
            return AgentCoordinator.CollaborationResult.failure(
                    "抱歉，处理您的请求时出现错误: " + e.getMessage(),
                    Collections.emptyList()
            );
        }
    }

    public String chatWithAgent(String agentType, String sessionId, String userMessage) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }

        log.info("Direct agent call. agentType={}, sessionId={}", agentType, sessionId);

        try {
            AgentType type = AgentType.fromCode(agentType);
            if (type != null) {
                Optional<String> result = agentRegistry.execute(type, sessionId, userMessage);
                if (result.isPresent()) {
                    return result.get();
                }
            }
            return "未知的 Agent 类型: " + agentType;
        } catch (Exception e) {
            log.error("Agent call failed. agentType={}", agentType, e);
            return "Agent 调用失败: " + e.getMessage();
        }
    }

    /**
     * Stream output for a direct agent call.
     */
    public Flux<String> streamWithAgent(String agentType, String sessionId, String userMessage) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }

        AgentType type = AgentType.fromCode(agentType);
        if (type == null) {
            return Flux.error(new IllegalArgumentException("Unknown Agent type: " + agentType));
        }

        BaseAgent agent = getAgent(type);
        if (agent == null) {
            return Flux.error(new IllegalStateException("Agent not available: " + type.getCode()));
        }

        final String safeSessionId = sessionId;
        final String safeUserMessage = userMessage == null ? "" : userMessage;
        return agent.streamExecute(safeSessionId, safeUserMessage);
    }

    public AgentCoordinator.CollaborationResult collaborate(String sessionId, String userMessage, AgentType... agents) {
        if (sessionId == null || sessionId.isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }

        if (agents == null || agents.length == 0) {
            return AgentCoordinator.CollaborationResult.failure("未指定 Agent", Collections.emptyList());
        }

        return agentCoordinator.executeDirect(sessionId, userMessage, agents);
    }

    public IntentDetector.IntentResult detectIntent(String message) {
        return intentDetector.detect(message);
    }

    public SessionData getSessionContext(String sessionId) {
        return sessionManager.getSession(sessionId);
    }

    public void clearMemory(String sessionId) {
        sessionManager.clearSession(sessionId);
        log.info("Session memory cleared: {}", sessionId);
    }

    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeSessions", sessionManager.getActiveSessionCount());
        stats.put("registeredAgents", agentRegistry.getRegisteredCount());
        stats.put("availableAgents", new String[]{"voucher", "report", "tax", "query", "audit", "vendor"});

        Map<String, Boolean> agentStatus = new HashMap<>();
        for (AgentType type : AgentType.values()) {
            agentStatus.put(type.getCode(), agentRegistry.isAvailable(type));
        }
        stats.put("agentStatus", agentStatus);
        stats.put("monitorStats", agentMonitor.getAllStats());
        stats.put("sessionStats", sessionManager.getStats());

        return stats;
    }

    public String getMonitorReport() {
        return agentMonitor.getSummaryReport();
    }

    private BaseAgent getAgent(AgentType type) {
        return switch (type) {
            case VOUCHER -> voucherAgent;
            case REPORT -> reportAgent;
            case TAX -> taxAgent;
            case QUERY -> queryAgent;
            case AUDIT -> auditAgent;
            case VENDOR -> vendorAnalysisAgent;
            case ROUTER -> routerAgent;
        };
    }
}
