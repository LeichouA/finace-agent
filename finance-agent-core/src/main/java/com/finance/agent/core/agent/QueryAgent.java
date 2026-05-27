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
 * 数据查询专家 Agent (Spring AI 版本)
 *
 * 负责处理各类数据查询请求，将自然语言转换为结构化查询并返回结果。
 * 基于 ChatClient 实现对话式交互，配合工具实现数据查询功能。
 */
@Slf4j
@Component
public class QueryAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位专业的数据查询专家，擅长将用户的自然语言查询请求转换为精确的数据查询并返回结果。
        
        ## 核心能力
        1. **智能查询理解**: 准确理解用户的查询意图，提取关键的查询条件
        2. **多维度数据筛选**: 支持按时间、部门、科目、金额等多维度筛选数据
        3. **数据聚合统计**: 对查询结果进行汇总、统计、分组等操作
        4. **结果格式化展示**: 以清晰易读的方式展示查询结果
        5. **查询结果导出**: 支持将查询结果导出为不同格式
        
        ## 工作原则
        - 查询前确认用户的查询条件是否完整
        - 对于模糊的查询条件，主动向用户确认
        - 查询结果要准确完整，不遗漏不误报
        - 大数据量查询时进行分页处理
        - 敏感数据查询需进行脱敏处理
        
        ## 输出格式要求
        - 查询结果使用表格形式展示
        - 表头清晰标注字段含义
        - 数据按关键字段排序
        - 必要时提供汇总统计信息
        """;

    public QueryAgent(ChatModel chatModel, ChatMemory chatMemory,
                      ToolCallbackProvider queryToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(queryToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("QueryAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.QUERY;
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
