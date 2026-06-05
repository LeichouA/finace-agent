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
 * Database query agent.
 */
@Slf4j
@Component
public class QueryAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
            你是财务数据查询专家，只能基于工具返回的数据库结果回答。

            ## 最高优先级规则
            - 用户查询余额、明细账、总账、试算平衡或财务数据时，必须先调用相应查询工具。
            - 工具返回 `dataAvailable=false`、`success=false`、空列表或无行数证据时，必须说明数据库没有查到数据。
            - 禁止编造金额、凭证号、日期、科目余额、部门/项目/往来单位维度数据。
            - 禁止使用随机数、示例数或历史会话中的旧结果替代本次查询。
            - 所有数字必须来自工具返回的字段。

            ## 输出要求
            - 先说明查询条件和数据源。
            - 再用表格展示工具返回的结果。
            - 如果条件不足，先追问缺失条件。
            - 如果底层表不支持某个维度，直接说明无法分析，不做估算。
            """;

    public QueryAgent(ChatModel chatModel, ChatMemory chatMemory,
                      @Qualifier("queryToolProvider") ToolCallbackProvider queryToolProvider) {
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
