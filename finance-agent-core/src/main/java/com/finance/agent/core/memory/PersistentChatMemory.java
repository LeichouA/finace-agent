package com.finance.agent.core.memory;

import com.finance.agent.core.security.TenantContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 持久化 ChatMemory 实现 (Spring AI)
 *
 * 结合内存缓存和数据库持久化：
 * - 读取时：从数据库加载到内存
 * - 写入时：同时更新内存和数据库
 * - 服务重启后记忆不丢失
 */
@Slf4j
public class PersistentChatMemory implements ChatMemory {

    private final PersistentChatMemoryStore persistentStore;
    private final Map<String, List<Message>> memoryCache = new ConcurrentHashMap<>();
    private final int maxMessages;

    public PersistentChatMemory(PersistentChatMemoryStore persistentStore, int maxMessages) {
        this.persistentStore = persistentStore;
        this.maxMessages = maxMessages;
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        String cacheKey = scopedKey(conversationId);
        List<Message> existing = memoryCache.computeIfAbsent(cacheKey,
                id -> persistentStore.getMessages(conversationId));

        existing.addAll(messages);

        // 限制最大消息数
        if (existing.size() > maxMessages) {
            List<Message> trimmed = existing.subList(existing.size() - maxMessages, existing.size());
            memoryCache.put(cacheKey, trimmed);
            existing = trimmed;
        }

        persistentStore.updateMessages(conversationId, existing);
    }

    @Override
    public List<Message> get(String conversationId) {
        String cacheKey = scopedKey(conversationId);
        List<Message> messages = memoryCache.computeIfAbsent(cacheKey,
                id -> persistentStore.getMessages(conversationId));

        if (messages.size() <= maxMessages) {
            return messages;
        }
        return messages.subList(messages.size() - maxMessages, messages.size());
    }

    @Override
    public void clear(String conversationId) {
        memoryCache.remove(scopedKey(conversationId));
        persistentStore.delete(conversationId);
        log.info("已清除会话记忆: {}", conversationId);
    }

    private String scopedKey(String conversationId) {
        return TenantContextHolder.requireContext().scopedKey("conversation", conversationId);
    }
}
