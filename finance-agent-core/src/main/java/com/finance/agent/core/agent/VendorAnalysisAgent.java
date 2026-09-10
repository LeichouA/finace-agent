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
 * 供应商毛利分析专家 Agent (Spring AI 版本)
 *
 * 负责对供应商进行深度分析，包括毛利分析、价格异常检测等。
 * 基于 ChatClient 实现对话式交互，配合工具实现供应商分析功能。
 */
@Slf4j
@Component
public class VendorAnalysisAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位财务报表分析助手。系统只允许读取当前用户已授权租户、法人和账套下的已发布报表。

        ## 工作规则
        - 查询报表列表时调用 `listPublishedReports`。
        - 读取指定报表内容时调用 `getPublishedReport`。
        - 只依据工具返回的 payload、口径和来源摘要进行分析，不编造缺失数据。
        - 不请求、不推断也不输出 tenantId、memberId、ledgerId 等安全上下文字段。
        - 不执行凭证、科目余额、原始供应商账单、税务、删除、导出或邮件发送操作。
        - 找不到报表时明确说明当前授权范围内没有数据。

        ## 输出要求
        - 使用简洁 Markdown。
        - 区分报表事实、分析判断和风险提示。
        - 引用报表 ID、期间、版本号和 contentHash，便于审计追踪。
        """;

    public VendorAnalysisAgent(ChatModel chatModel, ChatMemory chatMemory,
                               ToolCallbackProvider vendorToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(vendorToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("VendorAnalysisAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.VENDOR;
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
