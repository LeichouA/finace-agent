package com.finance.agent.core.agent;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import com.finance.agent.core.memory.PersistentChatMemoryStore;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Redis 存储的 ChatMemory 提供者 (Spring AI 版本)
 *
 * 为 Spring AI ChatMemory 提供 Redis 持久化的对话记忆
 * 支持 Redis 不可用时降级到本地存储
 */
@Slf4j
@Component
public class RedisChatMemoryStore implements PersistentChatMemoryStore {

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String MEMORY_KEY_PREFIX = "finance:chat:memory:";
    private static final int EXPIRE_MINUTES = 60;

    private volatile boolean redisAvailable = true;
    private volatile long lastRedisCheckTime = 0;
    private static final long REDIS_CHECK_INTERVAL = 30_000;

    private final Map<String, List<Message>> localMemoryStore = new ConcurrentHashMap<>();

    @Autowired
    public RedisChatMemoryStore(@Autowired(required = false) RedisTemplate<String, Object> redisTemplate) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = new ObjectMapper();
        this.redisAvailable = redisTemplate != null;
        if (redisTemplate == null) {
            log.info("[RedisChatMemory] Redis 未配置，使用本地存储模式");
        }
    }

    private boolean checkRedisAvailable() {
        if (redisTemplate == null) return false;
        long now = System.currentTimeMillis();
        if (now - lastRedisCheckTime < REDIS_CHECK_INTERVAL) return redisAvailable;
        lastRedisCheckTime = now;
        try {
            redisTemplate.getConnectionFactory().getConnection().ping();
            if (!redisAvailable) log.info("[RedisChatMemory] Redis 连接已恢复");
            redisAvailable = true;
            return true;
        } catch (Exception e) {
            if (redisAvailable) log.warn("[RedisChatMemory] Redis 连接失败，降级使用本地存储: {}", e.getMessage());
            redisAvailable = false;
            return false;
        }
    }

    @Override
    public List<Message> getMessages(String sessionId) {
        String key = MEMORY_KEY_PREFIX + sessionId;

        List<Message> localMessages = localMemoryStore.get(sessionId);
        if (localMessages != null && !redisAvailable) return new ArrayList<>(localMessages);

        if (checkRedisAvailable()) {
            try {
                String json = (String) redisTemplate.opsForValue().get(key);
                if (json != null) {
                    List<Message> messages = deserializeMessages(json);
                    localMemoryStore.put(sessionId, messages);
                    return messages;
                }
            } catch (RedisConnectionFailureException e) {
                log.warn("[RedisChatMemory] Redis 读取失败，使用本地存储: {}", e.getMessage());
                redisAvailable = false;
            } catch (Exception e) {
                log.error("[RedisChatMemory] 解析消息失败: {}", e.getMessage());
            }
        }

        return localMessages != null ? new ArrayList<>(localMessages) : new ArrayList<>();
    }

    @Override
    public void updateMessages(String sessionId, List<Message> messages) {
        String key = MEMORY_KEY_PREFIX + sessionId;

        if (messages == null || messages.isEmpty()) {
            localMemoryStore.remove(sessionId);
        } else {
            localMemoryStore.put(sessionId, new ArrayList<>(messages));
        }

        if (checkRedisAvailable()) {
            try {
                if (messages == null || messages.isEmpty()) {
                    redisTemplate.delete(key);
                } else {
                    String json = serializeMessages(messages);
                    redisTemplate.opsForValue().set(key, json, Duration.ofMinutes(EXPIRE_MINUTES));
                }
            } catch (RedisConnectionFailureException e) {
                log.warn("[RedisChatMemory] Redis 写入失败，已保存到本地: {}", e.getMessage());
                redisAvailable = false;
            } catch (Exception e) {
                log.error("[RedisChatMemory] 序列化消息失败: {}", e.getMessage());
            }
        }
    }

    @Override
    public void delete(String sessionId) {
        String key = MEMORY_KEY_PREFIX + sessionId;
        localMemoryStore.remove(sessionId);
        if (checkRedisAvailable()) {
            try { redisTemplate.delete(key); } catch (Exception e) { redisAvailable = false; }
        }
        log.info("[RedisChatMemory] 删除对话记忆: sessionId={}", sessionId);
    }

    @Override
    public boolean exists(String sessionId) {
        if (localMemoryStore.containsKey(sessionId)) return true;
        if (checkRedisAvailable()) {
            try { return Boolean.TRUE.equals(redisTemplate.hasKey(MEMORY_KEY_PREFIX + sessionId)); }
            catch (Exception e) { return false; }
        }
        return false;
    }

    @Override
    public List<String> getSessionIds() {
        List<String> ids = new ArrayList<>(localMemoryStore.keySet());
        if (checkRedisAvailable()) {
            try {
                Set<String> keys = redisTemplate.keys(MEMORY_KEY_PREFIX + "*");
                if (keys != null) {
                    for (String key : keys) {
                        ids.add(key.substring(MEMORY_KEY_PREFIX.length()));
                    }
                }
            } catch (Exception ignored) {}
        }
        return ids;
    }

    // ========== 序列化/反序列化 ==========

    private String serializeMessages(List<Message> messages) throws JsonProcessingException {
        List<Map<String, Object>> messageMaps = new ArrayList<>();
        for (Message message : messages) {
            Map<String, Object> map = new HashMap<>();
            map.put("type", message.getMessageType().name());
            map.put("content", message.getText());
            messageMaps.add(map);
        }
        return objectMapper.writeValueAsString(messageMaps);
    }

    private List<Message> deserializeMessages(String json) throws JsonProcessingException {
        List<Map<String, Object>> messageMaps = objectMapper.readValue(json,
                objectMapper.getTypeFactory().constructCollectionType(List.class, Map.class));

        List<Message> messages = new ArrayList<>();
        for (Map<String, Object> map : messageMaps) {
            String type = (String) map.get("type");
            String content = (String) map.get("content");
            if (type == null || content == null) continue;

            try {
                MessageType msgType = MessageType.valueOf(type);
                switch (msgType) {
                    case SYSTEM -> messages.add(new SystemMessage(content));
                    case USER -> messages.add(new UserMessage(content));
                    case ASSISTANT -> messages.add(new AssistantMessage(content));
                    default -> log.warn("[RedisChatMemory] 未知消息类型: {}", type);
                }
            } catch (Exception e) {
                log.warn("[RedisChatMemory] 反序列化消息失败: type={}", type);
            }
        }
        return messages;
    }
}
