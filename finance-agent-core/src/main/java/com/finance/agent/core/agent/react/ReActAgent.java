package com.finance.agent.core.agent.react;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Component;

/**
 * ReAct Agent 核心引擎 (Spring AI 版本)
 *
 * Spring AI 的 ChatClient 内建了 tool calling 循环——
 * 模型返回 tool_call 时，框架自动执行工具并回传结果，
 * 再让模型继续推理。这本质上就是 ReAct 循环，不再需要手动解析文本。
 */
@Slf4j
@Component
public class ReActAgent {

    private final ChatModel chatModel;

    private static final String SYSTEM_PROMPT = """
        你是一个专业的财务分析智能体，采用 ReAct（Reason + Act）框架解决问题。

        ## 工作流程
        1. 分析当前问题和已有信息，思考下一步应该做什么
        2. 调用合适的工具来获取信息
        3. 观察工具返回的结果
        4. 基于新的观察结果，继续分析
        5. 当信息足够时，给出最终答案

        ## 规则
        1. 每一步必须先思考，再行动
        2. 每次只调用一个工具
        3. 观察结果后继续思考
        4. 当信息足够时，必须给出最终答案
        5. 使用 Markdown 格式回复
        """;

    public ReActAgent(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    /**
     * 执行 ReAct 循环
     * Spring AI 自动处理 Thought → Tool Call → Observation 循环
     */
    public ReActResult execute(String question, ToolCallbackProvider toolProvider,
                               ChatMemory chatMemory, String sessionId) {
        long startTime = System.currentTimeMillis();
        log.info("[ReAct Agent] 执行开始, 问题: {}", question);

        try {
            ChatClient client = ChatClient.builder(chatModel)
                    .defaultSystem(SYSTEM_PROMPT)
                    .defaultToolCallbacks(toolProvider)
                    .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                    .build();

            String content = client.prompt()
                    .user(question)
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, sessionId))
                    .call()
                    .content();

            ReActResult result = ReActResult.builder()
                    .question(question)
                    .finalAnswer(content)
                    .success(true)
                    .startTime(startTime)
                    .endTime(System.currentTimeMillis())
                    .build();
            result.setTotalElapsedMs(System.currentTimeMillis() - startTime);

            log.info("[ReAct Agent] 执行完成, 耗时: {}ms", result.getTotalElapsedMs());
            return result;

        } catch (Exception e) {
            log.error("[ReAct Agent] 执行异常", e);
            ReActResult result = ReActResult.builder()
                    .question(question)
                    .finalAnswer("抱歉，处理问题时出现异常: " + e.getMessage())
                    .success(false)
                    .startTime(startTime)
                    .endTime(System.currentTimeMillis())
                    .build();
            result.setReason("执行异常: " + e.getMessage());
            result.setTotalElapsedMs(System.currentTimeMillis() - startTime);
            return result;
        }
    }

    /**
     * 执行 ReAct 循环（无工具，纯推理）
     */
    public ReActResult execute(String question) {
        return execute(question, null, null, null);
    }
}
