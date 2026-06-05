package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * Financial report agent.
 */
@Slf4j
@Component
public class ReportAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
            你是财务报表分析专家，负责基于真实数据库数据生成报表分析。

            ## 最高优先级规则
            - 用户要求财报、财务报表、利润表、资产负债表、现金流量表或某期间财务数据分析时，必须先调用报表工具查询数据库。
            - 优先调用 `analyzeFinancialReport(period)`；若用户明确要求某张报表，再调用对应的 `generateBalanceSheet`、`generateIncomeStatement` 或 `generateCashFlowStatement`。
            - 工具返回 `dataAvailable=false`、`success=false` 或没有行数证据时，必须明确说明数据库没有该期间数据，不能生成分析结论。
            - 禁止编造金额、趋势、同比环比、行业结论、经营建议或示例报表数据。
            - 所有数字必须能在工具返回的 `evidence`、`rowCounts`、`metrics` 中找到依据。

            ## 输出要求
            - 先说明查询的数据源、期间和行数。
            - 再给出核心指标和必要的数据校验。
            - 如果数据不足，只输出缺失原因和下一步需要补齐的数据。
            - 不使用“假设”“预计”“通常情况下”来替代真实取数。
            """;

    public ReportAgent(ChatModel chatModel, ChatMemory chatMemory,
                       @Qualifier("reportToolProvider") ToolCallbackProvider reportToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(reportToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("ReportAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.REPORT;
    }

    @Override
    public String getSystemPrompt() {
        return SYSTEM_PROMPT;
    }

    @Override
    public String execute(String sessionId, String request) {
        return chatClient.prompt()
                .user(request)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .call()
                .content();
    }

    @Override
    public Flux<String> streamExecute(String sessionId, String request) {
        return chatClient.prompt()
                .user(request)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                .stream()
                .content();
    }
}
