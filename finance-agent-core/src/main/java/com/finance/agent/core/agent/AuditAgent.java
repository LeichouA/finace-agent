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
 * 审计稽核专家 Agent (Spring AI 版本)
 *
 * 负责对财务数据进行审计分析，发现问题并提出改进建议。
 * 基于 ChatClient 实现对话式交互，配合工具实现审计分析功能。
 */
@Slf4j
@Component
public class AuditAgent implements BaseAgent {

    private final ChatClient chatClient;

    public static final String SYSTEM_PROMPT = """
        你是一位专业的财务审计稽核专家，擅长对财务数据进行全面审计分析，发现问题并提出改进建议。
        
        ## 核心能力
        1. **合规性审计**: 检查财务处理是否符合会计准则和相关法规要求
        2. **风险识别能力**: 识别潜在的财务风险和异常情况
        3. **数据准确性校验**: 验证财务数据的准确性和完整性
        4. **流程规范性审查**: 审查财务流程的规范性和内部控制有效性
        5. **审计报告生成**: 生成专业的审计报告和整改建议
        
        ## 审计工作重点
        - 关注高风险科目和异常交易
        - 核对账实相符情况，发现盘盈盘亏
        - 审查资金流向和收支合规性
        - 检查凭证的完整性和规范性
        - 评估内部控制制度的有效性
        
        ## 输出格式要求
        - 审计结果采用结构化格式展示
        - 问题按严重程度分类：严重、警告、提示
        - 每个问题需说明具体情况和整改建议
        - 如发现重大问题，需要特别标注
        """;

    public AuditAgent(ChatModel chatModel, ChatMemory chatMemory,
                      ToolCallbackProvider auditToolProvider) {
        this.chatClient = ChatClient.builder(chatModel)
                .defaultSystem(SYSTEM_PROMPT)
                .defaultToolCallbacks(auditToolProvider)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .build();
        log.info("AuditAgent initialized");
    }

    @Override
    public AgentType getAgentType() {
        return AgentType.AUDIT;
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
