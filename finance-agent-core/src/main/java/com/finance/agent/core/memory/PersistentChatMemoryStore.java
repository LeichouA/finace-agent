package com.finance.agent.core.memory;

import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;

import java.util.List;

/**
 * 持久化聊天记忆存储接口 (Spring AI 版本)
 *
 * 定义记忆的持久化操作，支持数据库或Redis存储
 */
public interface PersistentChatMemoryStore {

    /**
     * 获取会话的所有消息
     */
    List<Message> getMessages(String sessionId);

    /**
     * 更新会话消息
     */
    void updateMessages(String sessionId, List<Message> messages);

    /**
     * 删除会话记忆
     */
    void delete(String sessionId);

    /**
     * 检查会话是否存在
     */
    boolean exists(String sessionId);

    /**
     * 获取会话ID列表
     */
    List<String> getSessionIds();
}
