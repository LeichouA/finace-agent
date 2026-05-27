package com.finance.agent.core.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 会话管理器（Redis存储版，支持降级到本地存储）
 *
 * 统一管理会话上下文，提供：
 * 1. 会话存储和检索（Redis持久化，失败时降级到本地存储）
 * 2. 自动过期清理
 * 3. 会话容量限制
 * 4. 分布式支持
 */
@Slf4j
@Component
public class SessionManager {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Redis 是否可用
     */
    private volatile boolean redisAvailable = true;

    /**
     * 上次检查 Redis 可用性的时间
     */
    private volatile long lastRedisCheckTime = 0;

    /**
     * Redis 健康检查间隔（毫秒）
     */
    private static final long REDIS_CHECK_INTERVAL = 30_000;

    /**
     * Redis key 前缀
     */
    private static final String SESSION_KEY_PREFIX = "finance:session:";

    /**
     * 会话索引 key（用于统计和清理）
     */
    private static final String SESSION_INDEX_KEY = "finance:session:index";

    /**
     * 最大会话数
     */
    @Value("${agent.session.max-sessions:10000}")
    private int maxSessions = 10000;

    /**
     * 会话过期时间（分钟）
     */
    @Value("${agent.session.expire-minutes:60}")
    private int expireMinutes = 60;

    /**
     * 最大任务历史数
     */
    @Value("${agent.session.max-task-history:50}")
    private int maxTaskHistory = 50;

    /**
     * 统计（本地缓存）
     */
    private final AtomicInteger totalCreated = new AtomicInteger(0);
    private final AtomicInteger totalExpired = new AtomicInteger(0);

    /**
     * 本地缓存（减少Redis访问）
     */
    private final Map<String, SessionData> localCache = new ConcurrentHashMap<>();

    /**
     * 本地缓存过期时间（秒）
     */
    @Value("${agent.session.local-cache-ttl:30}")
    private int localCacheTtl = 30;

    /**
     * 本地会话存储（Redis 不可用时的后备存储）
     */
    private final Map<String, SessionData> localSessionStore = new ConcurrentHashMap<>();

    /**
     * 构造函数，Redis 可选
     */
    @Autowired
    public SessionManager(@Autowired(required = false) RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.redisAvailable = redisTemplate != null;
        if (redisTemplate == null) {
            log.info("[SessionManager] Redis 未配置，使用本地存储模式");
        }
    }

    /**
     * 检查 Redis 是否可用
     */
    private boolean checkRedisAvailable() {
        if (redisTemplate == null) {
            return false;
        }

        long now = System.currentTimeMillis();
        if (now - lastRedisCheckTime < REDIS_CHECK_INTERVAL) {
            return redisAvailable;
        }

        lastRedisCheckTime = now;
        try {
            redisTemplate.getConnectionFactory().getConnection().ping();
            if (!redisAvailable) {
                log.info("[SessionManager] Redis 连接已恢复");
            }
            redisAvailable = true;
            return true;
        } catch (Exception e) {
            if (redisAvailable) {
                log.warn("[SessionManager] Redis 连接失败，降级使用本地存储: {}", e.getMessage());
            }
            redisAvailable = false;
            return false;
        }
    }

    /**
     * 获取或创建会话
     */
    public SessionData getOrCreateSession(String sessionId) {
        if (sessionId == null || sessionId.trim().isEmpty()) {
            sessionId = UUID.randomUUID().toString();
        }

        // 先查本地缓存
        SessionData cached = localCache.get(sessionId);
        if (cached != null) {
            cached.touch();
            return cached;
        }

        SessionData session = null;

        // 尝试从 Redis 获取
        if (checkRedisAvailable()) {
            try {
                String key = getSessionKey(sessionId);
                session = (SessionData) redisTemplate.opsForValue().get(key);
            } catch (RedisConnectionFailureException e) {
                log.warn("[SessionManager] Redis 读取失败，使用本地存储: {}", e.getMessage());
                redisAvailable = false;
            }
        }

        // 降级到本地存储
        if (session == null) {
            session = localSessionStore.get(sessionId);
        }

        if (session == null) {
            // 创建新会话
            session = new SessionData(sessionId);
            totalCreated.incrementAndGet();
            log.debug("[SessionManager] 创建新会话: {}", sessionId);
        }

        session.touch();

        // 压缩任务历史
        compressTaskHistory(session);

        // 保存会话
        saveSession(session);

        // 更新本地缓存
        localCache.put(sessionId, session);

        // 添加到 Redis 索引
        if (redisAvailable) {
            try {
                redisTemplate.opsForSet().add(SESSION_INDEX_KEY, sessionId);
            } catch (RedisConnectionFailureException e) {
                redisAvailable = false;
            }
        }

        return session;
    }

    /**
     * 获取会话（不创建）
     */
    public SessionData getSession(String sessionId) {
        if (sessionId == null) {
            return null;
        }

        // 先查本地缓存
        SessionData cached = localCache.get(sessionId);
        if (cached != null) {
            return cached;
        }

        SessionData session = null;

        // 尝试从 Redis 获取
        if (checkRedisAvailable()) {
            try {
                String key = getSessionKey(sessionId);
                session = (SessionData) redisTemplate.opsForValue().get(key);
            } catch (RedisConnectionFailureException e) {
                log.warn("[SessionManager] Redis 读取失败: {}", e.getMessage());
                redisAvailable = false;
            }
        }

        // 降级到本地存储
        if (session == null) {
            session = localSessionStore.get(sessionId);
        }

        if (session != null) {
            session.touch();
            localCache.put(sessionId, session);
        }

        return session;
    }

    /**
     * 保存会话到Redis
     */
    public void saveSession(SessionData session) {
        if (session == null) {
            return;
        }

        // 同时保存到本地存储作为备份
        localSessionStore.put(session.getSessionId(), session);

        if (checkRedisAvailable()) {
            try {
                String key = getSessionKey(session.getSessionId());
                redisTemplate.opsForValue().set(key, session, Duration.ofMinutes(expireMinutes));
                log.debug("[SessionManager] 保存会话到Redis: {}", session.getSessionId());
            } catch (RedisConnectionFailureException e) {
                log.warn("[SessionManager] Redis 保存失败，使用本地存储: {}", e.getMessage());
                redisAvailable = false;
            }
        }
    }

    /**
     * 清除会话
     */
    public void clearSession(String sessionId) {
        if (sessionId == null) {
            return;
        }

        // 清除本地存储
        localSessionStore.remove(sessionId);
        localCache.remove(sessionId);

        if (checkRedisAvailable()) {
            try {
                String key = getSessionKey(sessionId);
                Boolean deleted = redisTemplate.delete(key);
                redisTemplate.opsForSet().remove(SESSION_INDEX_KEY, sessionId);

                if (Boolean.TRUE.equals(deleted)) {
                    totalExpired.incrementAndGet();
                    log.info("[SessionManager] 清除会话: {}", sessionId);
                }
            } catch (RedisConnectionFailureException e) {
                log.warn("[SessionManager] Redis 清除失败: {}", e.getMessage());
                redisAvailable = false;
                totalExpired.incrementAndGet();
            }
        } else {
            totalExpired.incrementAndGet();
            log.info("[SessionManager] 清除本地会话: {}", sessionId);
        }
    }

    /**
     * 添加任务结果到历史
     */
    public void addTaskResult(String sessionId, TaskResult result) {
        SessionData session = getOrCreateSession(sessionId);

        SessionData.TaskData taskData = SessionData.TaskData.fromTaskResult(result);
        if (taskData != null) {
            session.getTaskHistory().add(taskData);
        }

        // 同时将结果存入共享数据
        if (result.getAgentType() != null) {
            String resultKey = result.getAgentType().getCode() + "_last_result";
            session.getSharedData().put(resultKey, result.getContent());
        }

        // 提取关键数据
        if (result.getExtractedData() != null) {
            session.getSharedData().putAll(result.getExtractedData());
        }

        // 压缩任务历史
        compressTaskHistory(session);

        // 保存
        saveSession(session);

        log.debug("[SessionManager] 添加任务结果: sessionId={}, agentType={}",
                sessionId, result.getAgentType());
    }

    /**
     * 存储数据到会话上下文
     */
    public void put(String sessionId, String key, Object value) {
        SessionData session = getOrCreateSession(sessionId);
        session.getSharedData().put(key, value);
        saveSession(session);

        log.debug("[SessionManager] sessionId={}, put key={}", sessionId, key);
    }

    /**
     * 从会话上下文获取数据
     */
    @SuppressWarnings("unchecked")
    public <T> Optional<T> get(String sessionId, String key) {
        SessionData session = getSession(sessionId);
        if (session == null) {
            return Optional.empty();
        }
        return Optional.ofNullable((T) session.getSharedData().get(key));
    }

    /**
     * 获取活跃会话数（近似值）
     */
    public int getActiveSessionCount() {
        if (checkRedisAvailable()) {
            try {
                Long size = redisTemplate.opsForSet().size(SESSION_INDEX_KEY);
                return size != null ? size.intValue() : localSessionStore.size();
            } catch (RedisConnectionFailureException e) {
                redisAvailable = false;
            }
        }
        return localSessionStore.size();
    }

    /**
     * 获取统计信息
     */
    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("activeSessions", getActiveSessionCount());
        stats.put("localCacheSize", localCache.size());
        stats.put("localSessionStoreSize", localSessionStore.size());
        stats.put("redisAvailable", redisAvailable);
        stats.put("maxSessions", maxSessions);
        stats.put("expireMinutes", expireMinutes);
        stats.put("totalCreated", totalCreated.get());
        stats.put("totalExpired", totalExpired.get());
        return stats;
    }

    /**
     * 定时清理过期会话（每5分钟执行）
     */
    @Scheduled(fixedRate = 5 * 60 * 1000)
    public void cleanupExpiredSessions() {
        log.debug("[SessionManager] 开始清理过期会话...");

        // 清理本地缓存
        localCache.clear();

        // 先清理本地存储中的过期会话
        LocalDateTime expireTime = LocalDateTime.now().minusMinutes(expireMinutes);
        int localCleared = 0;

        Iterator<Map.Entry<String, SessionData>> iterator = localSessionStore.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, SessionData> entry = iterator.next();
            SessionData session = entry.getValue();
            if (session.getLastAccessedAt() != null &&
                session.getLastAccessedAt().isBefore(expireTime)) {
                iterator.remove();
                localCache.remove(entry.getKey());
                totalExpired.incrementAndGet();
                localCleared++;
            }
        }

        if (localCleared > 0) {
            log.info("[SessionManager] 清理本地过期会话: {} 个", localCleared);
        }

        // 尝试清理 Redis 中的过期会话
        if (!checkRedisAvailable()) {
            return;
        }

        try {
            // 获取所有会话ID
            Set<Object> sessionIds = redisTemplate.opsForSet().members(SESSION_INDEX_KEY);
            if (sessionIds == null || sessionIds.isEmpty()) {
                return;
            }

            int cleared = 0;

            for (Object obj : sessionIds) {
                String sessionId = (String) obj;
                String key = getSessionKey(sessionId);

                SessionData session = (SessionData) redisTemplate.opsForValue().get(key);

                if (session == null) {
                    // Redis中不存在，从索引中移除
                    redisTemplate.opsForSet().remove(SESSION_INDEX_KEY, sessionId);
                    cleared++;
                } else if (session.getLastAccessedAt() != null &&
                           session.getLastAccessedAt().isBefore(expireTime)) {
                    // 已过期，删除
                    redisTemplate.delete(key);
                    redisTemplate.opsForSet().remove(SESSION_INDEX_KEY, sessionId);
                    localSessionStore.remove(sessionId);
                    localCache.remove(sessionId);
                    totalExpired.incrementAndGet();
                    cleared++;
                }
            }

            if (cleared > 0) {
                log.info("[SessionManager] 清理Redis过期会话: {} 个, 当前活跃: {} 个",
                        cleared, getActiveSessionCount());
            }
        } catch (RedisConnectionFailureException e) {
            log.warn("[SessionManager] Redis 清理失败，已清理本地存储: {}", e.getMessage());
            redisAvailable = false;
        }
    }

    /**
     * 清空所有会话
     */
    public void clearAll() {
        // 清空本地存储
        int localSize = localSessionStore.size();
        localSessionStore.clear();
        localCache.clear();

        if (checkRedisAvailable()) {
            try {
                Set<Object> sessionIds = redisTemplate.opsForSet().members(SESSION_INDEX_KEY);
                if (sessionIds != null) {
                    for (Object obj : sessionIds) {
                        String sessionId = (String) obj;
                        redisTemplate.delete(getSessionKey(sessionId));
                    }
                }

                redisTemplate.delete(SESSION_INDEX_KEY);
                totalExpired.addAndGet(localSize);
                log.info("[SessionManager] 清空所有会话");
            } catch (RedisConnectionFailureException e) {
                log.warn("[SessionManager] Redis 清空失败: {}", e.getMessage());
                redisAvailable = false;
                totalExpired.addAndGet(localSize);
                log.info("[SessionManager] 清空本地所有会话");
            }
        } else {
            totalExpired.addAndGet(localSize);
            log.info("[SessionManager] 清空本地所有会话");
        }
    }

    /**
     * 构建协作上下文描述
     */
    public String buildCollaborationContext(String sessionId) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n\n【协作上下文】\n");

        SessionData session = getSession(sessionId);
        if (session == null) {
            return sb.append("【无历史上下文】\n").toString();
        }

        // 添加任务历史摘要
        List<SessionData.TaskData> history = session.getTaskHistory();
        if (!history.isEmpty()) {
            sb.append("【已完成任务】\n");
            int count = Math.min(5, history.size()); // 只显示最近5个
            for (int i = history.size() - count; i < history.size(); i++) {
                SessionData.TaskData task = history.get(i);
                AgentType agentType = AgentType.fromCode(task.getAgentTypeCode());
                sb.append(String.format("- %s(%s): %s\n",
                        agentType != null ? agentType.getName() : task.getAgentTypeCode(),
                        agentType != null ? agentType.getAlias() : "",
                        "SUCCESS".equals(task.getStatus()) ? "成功" : "失败"));
            }
        }

        // 添加关键数据
        Map<String, Object> shared = session.getSharedData();
        if (shared.containsKey("last_count")) {
            sb.append(String.format("- 最近统计数量: %s %s\n",
                    shared.get("last_count"),
                    shared.getOrDefault("last_count_unit", "")));
        }
        if (Boolean.TRUE.equals(shared.get("has_anomaly"))) {
            sb.append("- 存在异常数据\n");
        }

        sb.append("【请基于以上协作上下文完成当前任务】\n");
        return sb.toString();
    }

    private String getSessionKey(String sessionId) {
        return SESSION_KEY_PREFIX + sessionId;
    }

    private void compressTaskHistory(SessionData session) {
        while (session.getTaskHistory().size() > maxTaskHistory) {
            session.getTaskHistory().remove(0);
        }
    }
}
