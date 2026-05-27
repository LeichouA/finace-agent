package com.finance.agent.core.agent;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Agent 工厂 (Spring AI 版本)
 *
 * 统一管理 Agent 的创建和配置
 * 基于 ChatClient.Builder 替代原有的 AiServices.Builder
 */
@Slf4j
@Component
public class AgentFactory {

    private final ChatModel chatModel;
    private final ChatMemory chatMemory;

    private static final int MAX_MEMORY_MESSAGES = 20;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy年MM月dd日");

    public AgentFactory(ChatModel chatModel, ChatMemory chatMemory) {
        this.chatModel = chatModel;
        this.chatMemory = chatMemory;
    }

    /**
     * 创建 Agent 构建器
     */
    public AgentBuilder builder(Class<?> agentClass) {
        return new AgentBuilder(agentClass);
    }

    /**
     * 获取日期前缀系统消息
     */
    public String generateDatePrefix() {
        return "今天是：" + LocalDate.now().format(DATE_FORMATTER);
    }

    /**
     * 清除会话记忆
     */
    public void clearMemory(String sessionId) {
        chatMemory.clear(sessionId);
        log.info("[AgentFactory] 已清除会话记忆: {}", sessionId);
    }

    /**
     * Agent 构建器
     */
    public class AgentBuilder {

        private final Class<?> agentClass;
        private final List<ToolCallback> toolCallbacks = new ArrayList<>();
        private String systemMessage;

        public AgentBuilder(Class<?> agentClass) {
            this.agentClass = agentClass;
            this.systemMessage = generateDatePrefix();
        }

        /**
         * 设置工具 (通过 ToolCallbackProvider)
         */
        public AgentBuilder tools(ToolCallbackProvider... providers) {
            for (ToolCallbackProvider provider : providers) {
                Collections.addAll(toolCallbacks, provider.getToolCallbacks());
            }
            return this;
        }

        /**
         * 设置工具 (通过 ToolCallback 数组)
         */
        public AgentBuilder tools(ToolCallback... callbacks) {
            Collections.addAll(toolCallbacks, callbacks);
            return this;
        }

        /**
         * 设置系统消息
         */
        public AgentBuilder systemMessage(String message) {
            this.systemMessage = message;
            return this;
        }

        /**
         * 构建 ChatClient 实例
         */
        public ChatClient build() {
            ChatClient.Builder builder = ChatClient.builder(chatModel)
                    .defaultSystem(systemMessage)
                    .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build());

            if (!toolCallbacks.isEmpty()) {
                builder.defaultToolCallbacks(toolCallbacks.toArray(new ToolCallback[0]));
            }

            ChatClient client = builder.build();
            log.info("[AgentFactory] 创建 Agent: {}", agentClass.getSimpleName());
            return client;
        }
    }
}
