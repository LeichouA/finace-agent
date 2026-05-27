package com.finance.agent.service.agent;

import com.finance.agent.core.agent.*;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Agent 路由工具集
 *
 * 提供给 RouterAgent 调用其他 Agent 的能力
 * 独立组件，便于测试和维护
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AgentRouterTools {

    private final AgentRegistry agentRegistry;
    private final AgentMonitor agentMonitor;

    /**
     * 调用凭证专家
     */
    @Tool(description = "调用凭证专家处理凭证生成、分录处理、记账相关任务。" +
          "【重要】request参数必须原样传递用户的完整请求，不要修改、不要省略任何词语。" +
          "参数：sessionId-会话ID，request-用户的原始请求")
    public String callVoucherAgent(String sessionId, String request) {
        return executeAgent(AgentType.VOUCHER, sessionId, request);
    }

    /**
     * 调用报表专家
     */
    @Tool(description = "调用报表专家处理报表编制、财务分析相关任务。" +
          "【重要】request参数必须原样传递用户的完整请求。" +
          "参数：sessionId-会话ID，request-用户的原始请求")
    public String callReportAgent(String sessionId, String request) {
        return executeAgent(AgentType.REPORT, sessionId, request);
    }

    /**
     * 调用税务专家
     */
    @Tool(description = "调用税务专家处理税费计算、税务筹划、风险预警相关任务。" +
          "【重要】request参数必须原样传递用户的完整请求。" +
          "参数：sessionId-会话ID，request-用户的原始请求")
    public String callTaxAgent(String sessionId, String request) {
        return executeAgent(AgentType.TAX, sessionId, request);
    }

    /**
     * 调用查询专家
     */
    @Tool(description = "调用查询专家处理账务查询、数据分析相关任务。" +
          "【重要】request参数必须原样传递用户的完整请求。" +
          "参数：sessionId-会话ID，request-用户的原始请求")
    public String callQueryAgent(String sessionId, String request) {
        return executeAgent(AgentType.QUERY, sessionId, request);
    }

    /**
     * 调用审计专家
     */
    @Tool(description = "调用审计专家处理合规审计、风险识别相关任务。" +
          "【重要】request参数必须原样传递用户的完整请求。" +
          "参数：sessionId-会话ID，request-用户的原始请求")
    public String callAuditAgent(String sessionId, String request) {
        return executeAgent(AgentType.AUDIT, sessionId, request);
    }

    /**
     * 调用供应商分析专家
     */
    @Tool(description = "调用供应商分析专家处理供应商销售分析、成本毛利分析相关任务。" +
          "【重要】request参数必须原样传递用户的完整请求。" +
          "参数：sessionId-会话ID，request-用户的原始请求")
    public String callVendorAnalysisAgent(String sessionId, String request) {
        return executeAgent(AgentType.VENDOR, sessionId, request);
    }

    /**
     * 并行调用多个 Agent
     */
    @Tool(description = "并行调用多个Agent处理复合任务。参数：sessionId-会话ID，agents-要调用的Agent列表(逗号分隔，如: voucher,report)，request-具体请求")
    public String callMultipleAgents(String sessionId, String agents, String request) {
        log.info("[AgentRouterTools] 并行调用 Agents: {}, 请求: {}", agents, request);

        StringBuilder results = new StringBuilder();
        String[] agentList = agents.split(",");

        for (String agent : agentList) {
            String trimmedAgent = agent.trim().toLowerCase();
            AgentType agentType = AgentType.fromCode(trimmedAgent);

            if (agentType != null) {
                try {
                    String result = executeAgent(agentType, sessionId, request);
                    results.append(String.format("【%s(%s)】\n%s\n\n",
                            agentType.getName(), agentType.getAlias(), result));
                } catch (Exception e) {
                    results.append(String.format("【%s(%s)】调用失败: %s\n\n",
                            agentType.getName(), agentType.getAlias(), e.getMessage()));
                    log.error("[AgentRouterTools] Agent {} 调用失败", agentType, e);
                }
            }
        }

        return results.toString();
    }

    /**
     * 执行单个 Agent
     */
    private String executeAgent(AgentType agentType, String sessionId, String request) {
        long startTime = System.currentTimeMillis();
        String traceId = agentMonitor.recordStart(agentType, sessionId, request);

        log.info("[AgentRouterTools] → {}: {}", agentType.getAlias(), request);

        try {
            String result = agentRegistry.execute(agentType, sessionId, request)
                    .orElseThrow(() -> new RuntimeException(
                            String.format("Agent %s 未注册或不可用", agentType)));

            long elapsed = System.currentTimeMillis() - startTime;
            agentMonitor.recordSuccess(traceId, agentType, elapsed);

            log.info("[AgentRouterTools] ← {} 返回，耗时: {}ms", agentType.getAlias(), elapsed);
            return result;

        } catch (Exception e) {
            long elapsed = System.currentTimeMillis() - startTime;
            agentMonitor.recordFailure(traceId, agentType, e.getMessage(), elapsed);

            log.error("[AgentRouterTools] {} 执行失败", agentType, e);
            throw new RuntimeException(String.format("Agent %s 执行失败: %s",
                    agentType.getAlias(), e.getMessage()), e);
        }
    }
}
