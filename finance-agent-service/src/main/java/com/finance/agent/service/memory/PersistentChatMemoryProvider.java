package com.finance.agent.service.memory;

import com.finance.agent.core.memory.PersistentChatMemoryStore;
import com.finance.agent.core.security.TenantContextHolder;
import com.finance.agent.core.security.TenantExecutionContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 持久化聊天记忆提供者 (Spring AI 版本)
 *
 * 结合内存缓存和数据库持久化：
 * - 读取时：从数据库加载到内存
 * - 写入时：同时更新内存和数据库
 * - 服务重启后记忆不丢失
 * - 定时清理过期会话
 *
 * 实现 Spring AI 的 ChatMemory 接口，供 MessageChatMemoryAdvisor 使用
 */
@Slf4j
@Component
public class PersistentChatMemoryProvider implements ChatMemory {

    private final PersistentChatMemoryStore persistentStore;
    private final MySqlPersistentChatMemoryStore mySqlStore;

    private final Map<String, List<Message>> memoryCache = new ConcurrentHashMap<>();
    private final Map<String, TenantExecutionContext> cacheContexts = new ConcurrentHashMap<>();
    private final Map<String, String> cacheConversationIds = new ConcurrentHashMap<>();

    /**
     * 最大消息数量
     */
    @Value("${agent.memory.max-messages:20}")
    private int maxMessages = 20;

    /**
     * 会话过期时间（小时）
     */
    @Value("${agent.memory.expire-hours:24}")
    private int expireHours = 24;

    /**
     * 内存缓存过期时间（分钟）
     */
    @Value("${agent.memory.cache-expire-minutes:60}")
    private int cacheExpireMinutes = 60;

    /**
     * 上次访问时间记录
     */
    private final Map<String, Long> lastAccessTime = new ConcurrentHashMap<>();

    public PersistentChatMemoryProvider(PersistentChatMemoryStore persistentStore) {
        this.persistentStore = persistentStore;
        this.mySqlStore = (persistentStore instanceof MySqlPersistentChatMemoryStore)
                ? (MySqlPersistentChatMemoryStore) persistentStore
                : null;
    }

    @PostConstruct
    public void init() {
        log.info("初始化持久化记忆提供者 (Spring AI)");
        log.info("配置: maxMessages={}, expireHours={}, cacheExpireMinutes={}",
                maxMessages, expireHours, cacheExpireMinutes);
        log.info("会话按租户惰性加载；启动阶段不会执行无租户的全局会话扫描");
    }

    // ========== ChatMemory 接口实现 ==========

    @Override
    public void add(String conversationId, List<Message> messages) {
        TenantExecutionContext context = TenantContextHolder.requireContext();
        String cacheKey = context.scopedKey("conversation", conversationId);
        rememberScope(cacheKey, conversationId, context);
        updateAccessTime(cacheKey);

        List<Message> existing = memoryCache.computeIfAbsent(cacheKey,
                id -> new ArrayList<>(persistentStore.getMessages(conversationId)));

        existing.addAll(messages);

        // 限制最大消息数
        if (existing.size() > maxMessages) {
            List<Message> trimmed = new ArrayList<>(
                    existing.subList(existing.size() - maxMessages, existing.size()));
            memoryCache.put(cacheKey, trimmed);
            existing = trimmed;
        }

        // 持久化到数据库
        try {
            persistentStore.updateMessages(conversationId, existing);
        } catch (Exception e) {
            log.error("持久化会话 {} 失败", conversationId, e);
        }
    }

    @Override
    public List<Message> get(String conversationId) {
        TenantExecutionContext context = TenantContextHolder.requireContext();
        String cacheKey = context.scopedKey("conversation", conversationId);
        rememberScope(cacheKey, conversationId, context);
        updateAccessTime(cacheKey);

        List<Message> messages = memoryCache.computeIfAbsent(cacheKey,
                id -> new ArrayList<>(persistentStore.getMessages(conversationId)));

        // 限制返回最大消息数
        if (messages.size() <= maxMessages) {
            return new ArrayList<>(messages);
        }
        return new ArrayList<>(messages.subList(messages.size() - maxMessages, messages.size()));
    }

    @Override
    public void clear(String conversationId) {
        log.info("清除会话记忆: {}", conversationId);

        TenantExecutionContext context = TenantContextHolder.requireContext();
        String cacheKey = context.scopedKey("conversation", conversationId);

        // 从内存移除
        memoryCache.remove(cacheKey);
        lastAccessTime.remove(cacheKey);
        cacheContexts.remove(cacheKey);
        cacheConversationIds.remove(cacheKey);

        // 从数据库删除
        persistentStore.delete(conversationId);
    }

    // ========== 额外管理方法 ==========

    /**
     * 检查会话是否存在
     */
    public boolean hasMemory(String sessionId) {
        TenantExecutionContext context = TenantContextHolder.requireContext();
        String cacheKey = context.scopedKey("conversation", sessionId);
        return memoryCache.containsKey(cacheKey) || persistentStore.exists(sessionId);
    }

    /**
     * 获取活跃会话数量
     */
    public int getActiveSessionCount() {
        return memoryCache.size();
    }

    /**
     * 持久化所有会话（用于定期保存）
     */
    public void persistAll() {
        log.info("持久化所有会话记忆，当前活跃会话: {}", memoryCache.size());

        for (Map.Entry<String, List<Message>> entry : memoryCache.entrySet()) {
            String cacheKey = entry.getKey();
            String sessionId = cacheConversationIds.get(cacheKey);
            TenantExecutionContext context = cacheContexts.get(cacheKey);
            List<Message> messages = entry.getValue();

            if (sessionId == null || context == null) {
                log.warn("跳过缺少租户元数据的会话缓存: {}", cacheKey);
                continue;
            }
            try {
                TenantContextHolder.runWith(context,
                        () -> persistentStore.updateMessages(sessionId, messages));
            } catch (Exception e) {
                log.error("持久化会话 {} 失败", sessionId, e);
            }
        }
    }

    /**
     * 定时清理过期会话（每小时执行）
     */
    @Scheduled(cron = "0 0 * * * ?")
    public void scheduledCleanup() {
        log.info("========== 开始定时清理过期会话 ==========");

        try {
            // 1. 清理内存缓存中的过期会话
            int memoryCleaned = cleanExpiredMemoryCache();
            log.info("清理内存缓存: {} 个过期会话", memoryCleaned);

            // 数据库清理由专用维护任务逐租户执行。这里禁止构造无范围 SYSTEM 上下文。

        } catch (Exception e) {
            log.error("定时清理过期会话失败", e);
        }

        log.info("========== 定时清理完成 ==========");
    }

    /**
     * 清理内存缓存中的过期会话
     */
    private int cleanExpiredMemoryCache() {
        long now = System.currentTimeMillis();
        long expireMs = cacheExpireMinutes * 60 * 1000L;
        int cleaned = 0;

        var iterator = memoryCache.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            String cacheKey = entry.getKey();
            String sessionId = cacheConversationIds.get(cacheKey);
            TenantExecutionContext context = cacheContexts.get(cacheKey);
            Long lastAccess = lastAccessTime.get(cacheKey);

            if (lastAccess != null && (now - lastAccess) > expireMs) {
                // 先持久化到数据库
                try {
                    if (sessionId != null && context != null) {
                        TenantContextHolder.runWith(context,
                                () -> persistentStore.updateMessages(sessionId, entry.getValue()));
                    }
                } catch (Exception e) {
                    log.warn("持久化过期会话 {} 失败", sessionId, e);
                }

                // 从内存移除
                iterator.remove();
                lastAccessTime.remove(cacheKey);
                cacheContexts.remove(cacheKey);
                cacheConversationIds.remove(cacheKey);
                cleaned++;
            }
        }

        return cleaned;
    }

    /**
     * 更新访问时间
     */
    private void updateAccessTime(String cacheKey) {
        lastAccessTime.put(cacheKey, System.currentTimeMillis());
    }

    private void rememberScope(
            String cacheKey,
            String conversationId,
            TenantExecutionContext context) {
        cacheContexts.put(cacheKey, context);
        cacheConversationIds.put(cacheKey, conversationId);
    }

    /**
     * 输出统计信息
     */
    private void printStats() {
        if (mySqlStore == null) return;

        MySqlPersistentChatMemoryStore.StorageStats stats = mySqlStore.getStorageStats();
        long activeCount = mySqlStore.countActiveSessions(1);
        long expiredCount = mySqlStore.countExpiredSessions(expireHours);

        log.info("=== 记忆存储统计 ===");
        log.info("内存缓存会话数: {}", memoryCache.size());
        log.info("数据库总会话数: {}", stats.getTotalConversations());
        log.info("数据库总消息数: {}", stats.getTotalMessages());
        log.info("最近1小时活跃会话: {}", activeCount);
        log.info("过期待清理会话: {}", expiredCount);
    }

    /**
     * 获取记忆存储统计信息
     */
    public MemoryStats getStats() {
        if (mySqlStore != null) {
            MySqlPersistentChatMemoryStore.StorageStats storageStats = mySqlStore.getStorageStats();
            return new MemoryStats(
                    memoryCache.size(),
                    storageStats.getTotalConversations(),
                    storageStats.getTotalMessages(),
                    mySqlStore.countActiveSessions(1),
                    mySqlStore.countExpiredSessions(expireHours)
            );
        }
        return new MemoryStats(memoryCache.size(), 0, 0, 0, 0);
    }

    /**
     * 记忆存储统计信息
     */
    public static class MemoryStats {
        private final int cachedSessionCount;
        private final long totalConversations;
        private final long totalMessages;
        private final long activeSessionCount;
        private final long expiredSessionCount;

        public MemoryStats(int cachedSessionCount, long totalConversations, long totalMessages,
                          long activeSessionCount, long expiredSessionCount) {
            this.cachedSessionCount = cachedSessionCount;
            this.totalConversations = totalConversations;
            this.totalMessages = totalMessages;
            this.activeSessionCount = activeSessionCount;
            this.expiredSessionCount = expiredSessionCount;
        }

        public int getCachedSessionCount() { return cachedSessionCount; }
        public long getTotalConversations() { return totalConversations; }
        public long getTotalMessages() { return totalMessages; }
        public long getActiveSessionCount() { return activeSessionCount; }
        public long getExpiredSessionCount() { return expiredSessionCount; }
    }
}
