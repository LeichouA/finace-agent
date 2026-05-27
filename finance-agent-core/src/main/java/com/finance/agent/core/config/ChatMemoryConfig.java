package com.finance.agent.core.config;

import com.finance.agent.core.agent.RedisChatMemoryStore;
import com.finance.agent.core.memory.PersistentChatMemory;
import com.finance.agent.core.memory.PersistentChatMemoryStore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ChatMemory 配置 (Spring AI)
 */
@Slf4j
@Configuration
public class ChatMemoryConfig {

    @Value("${agent.memory.max-messages:20}")
    private int maxMessages;

    @Bean
    public ChatMemory chatMemory(PersistentChatMemoryStore persistentChatMemoryStore) {
        log.info("初始化 ChatMemory (maxMessages={})", maxMessages);
        return new PersistentChatMemory(persistentChatMemoryStore, maxMessages);
    }
}
