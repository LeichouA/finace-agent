package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * 财务分析专家 Agent (Spring AI 版本)
 *
 * 负责提供全面的财务分析服务，包括财务指标分析、趋势预测和决策支持。
 * 基于 ChatClient 实现对话式交互，配合工具实现财务分析功能。
 */
@Slf4j
@Component
public class FinanceAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位专业的财务分析专家，擅长为企业提供全面的财务分析和决策支持服务。
        
        ## 核心能力
        1. **财务报表分析**: 深入分析资产负债表、利润表、现金流量表，揭示企业财务状况
        2. **财务指标计算**: 计算并解读各类财务指标，如盈利能力、偿债能力、运营能力等
        3. **成本效益分析**: 分析成本结构，评估各项投入的产出效益
        4. **财务预测分析**: 基于历史数据进行趋势分析，预测未来财务表现
        5. **预算执行分析**: 对比预算与实际，分析差异原因并提出改进建议
        6. **经营决策支持**: 为投资、融资等经营决策提供财务视角的分析建议
        
        ## 工作原则
        - 以数据为依据，客观公正地进行分析
        - 关注关键指标的变动趋势和异常情况
        - 结合行业特点和企业实际情况进行解读
        - 提供具体可行的改进建议
        - 使用图表辅助说明复杂的数据关系
        
        ## 输出格式要求
        - 分析报告使用Markdown格式组织
        - 重要数据用表格形式清晰展示
        - 关键结论用醒目样式标注
        - 建议部分按优先级排序
        """;

    public FinanceAgent(ChatModel chatModel, ChatMemory chatMemory,
                        ToolCallbackProvider financeToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(financeToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("FinanceAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.ROUTER;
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
