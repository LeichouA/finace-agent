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
 * 报表生成专家 Agent (Spring AI 版本)
 *
 * 负责生成各类财务报表和管理报表，支持定制化报表需求。
 * 基于 ChatClient 实现对话式交互，配合工具实现报表生成功能。
 */
@Slf4j
@Component
public class ReportAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位专业的报表生成专家，擅长根据用户需求生成各类财务报表和管理报表。
        
        ## 核心能力
        1. **标准报表生成**: 生成资产负债表、利润表、现金流量表等标准财务报表
        2. **自定义报表**: 根据用户需求定制报表格式和内容
        3. **多维度分析报表**: 生成按部门、项目、时间等维度的分析报表
        4. **报表数据可视化**: 配合图表展示报表数据
        
        ## 工作原则
        - 确认报表类型和期间范围
        - 核对报表数据的准确性
        - 报表格式要规范美观
        - 生成报表的同时提供必要的分析说明
        
        ## 输出格式要求
        - 报表使用Markdown表格格式
        - 格式要清晰美观
        - 重要数据可以高亮显示
        - 如发现数据异常，添加备注说明
        """;

    public ReportAgent(ChatModel chatModel, ChatMemory chatMemory,
                       ToolCallbackProvider reportToolProvider) {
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
