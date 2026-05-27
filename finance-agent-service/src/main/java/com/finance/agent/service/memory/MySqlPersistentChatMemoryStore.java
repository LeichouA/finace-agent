package com.finance.agent.service.memory;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.finance.agent.core.memory.PersistentChatMemoryStore;
import com.finance.agent.service.memory.entity.Conversation;
import com.finance.agent.service.memory.entity.ConversationMessage;
import com.finance.agent.service.memory.mapper.ConversationMapper;
import com.finance.agent.service.memory.mapper.ConversationMessageMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * MySQL 持久化聊天记忆存储 (Spring AI 版本)
 *
 * 实现 PersistentChatMemoryStore 接口，将对话记忆持久化到 MySQL 数据库
 * 使用 Spring AI 的 Message 类型替代 LangChain4j 的 ChatMessage
 * 支持过期会话清理
 */
@Slf4j
@Service
@Primary
@RequiredArgsConstructor
public class MySqlPersistentChatMemoryStore implements PersistentChatMemoryStore {

    private final ConversationMapper conversationMapper;
    private final ConversationMessageMapper messageMapper;

    @Override
    public List<Message> getMessages(String sessionId) {
        log.debug("从数据库加载会话记忆: {}", sessionId);

        LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ConversationMessage::getConversationId, sessionId)
               .orderByAsc(ConversationMessage::getId);

        List<ConversationMessage> dbMessages = messageMapper.selectList(wrapper);

        List<Message> messages = new ArrayList<>();
        for (ConversationMessage dbMsg : dbMessages) {
            messages.add(convertToMessage(dbMsg));
        }

        log.debug("加载 {} 条消息", messages.size());
        return messages;
    }

    @Override
    @Transactional
    public void updateMessages(String sessionId, List<Message> messages) {
        log.debug("更新会话记忆: {}, 消息数: {}", sessionId, messages.size());

        // 先删除旧消息
        LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ConversationMessage::getConversationId, sessionId);
        messageMapper.delete(wrapper);

        // 插入新消息
        List<ConversationMessage> dbMessages = new ArrayList<>();
        for (Message msg : messages) {
            ConversationMessage dbMsg = convertToDbMessage(sessionId, msg);
            dbMessages.add(dbMsg);
        }

        if (!dbMessages.isEmpty()) {
            // 批量插入
            for (ConversationMessage dbMsg : dbMessages) {
                messageMapper.insert(dbMsg);
            }
        }

        // 更新会话记录
        updateConversation(sessionId, messages);
    }

    @Override
    @Transactional
    public void delete(String sessionId) {
        log.info("删除会话记忆: {}", sessionId);

        // 删除消息
        LambdaQueryWrapper<ConversationMessage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ConversationMessage::getConversationId, sessionId);
        int deletedMessages = messageMapper.delete(wrapper);

        // 删除会话记录
        LambdaQueryWrapper<Conversation> convWrapper = new LambdaQueryWrapper<>();
        convWrapper.eq(Conversation::getConversationId, sessionId);
        int deletedConversations = conversationMapper.delete(convWrapper);

        log.info("已删除会话 {} 的 {} 条消息和 {} 条会话记录", sessionId, deletedMessages, deletedConversations);
    }

    @Override
    public boolean exists(String sessionId) {
        LambdaQueryWrapper<Conversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Conversation::getConversationId, sessionId);
        return conversationMapper.exists(wrapper);
    }

    @Override
    public List<String> getSessionIds() {
        LambdaQueryWrapper<Conversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(Conversation::getConversationId)
               .orderByDesc(Conversation::getUpdateTime);

        List<Conversation> conversations = conversationMapper.selectList(wrapper);
        List<String> sessionIds = new ArrayList<>();
        for (Conversation conv : conversations) {
            sessionIds.add(conv.getConversationId());
        }
        return sessionIds;
    }

    /**
     * 删除过期会话
     *
     * @param expireHours 过期时长（小时）
     * @return 删除的会话数量
     */
    @Transactional
    public int deleteExpiredSessions(int expireHours) {
        LocalDateTime expireTime = LocalDateTime.now().minusHours(expireHours);
        log.info("开始清理过期会话，过期时间阈值: {}", expireTime);

        // 查询过期会话
        LambdaQueryWrapper<Conversation> convWrapper = new LambdaQueryWrapper<>();
        convWrapper.select(Conversation::getConversationId, Conversation::getId)
                   .lt(Conversation::getUpdateTime, expireTime);

        List<Conversation> expiredConversations = conversationMapper.selectList(convWrapper);

        if (expiredConversations.isEmpty()) {
            log.info("没有过期会话需要清理");
            return 0;
        }

        List<String> expiredSessionIds = new ArrayList<>();
        for (Conversation conv : expiredConversations) {
            expiredSessionIds.add(conv.getConversationId());
        }

        log.info("发现 {} 个过期会话，准备清理", expiredSessionIds.size());

        // 删除过期消息
        LambdaQueryWrapper<ConversationMessage> msgWrapper = new LambdaQueryWrapper<>();
        msgWrapper.in(ConversationMessage::getConversationId, expiredSessionIds);
        int deletedMessages = messageMapper.delete(msgWrapper);

        // 删除过期会话记录
        LambdaQueryWrapper<Conversation> deleteWrapper = new LambdaQueryWrapper<>();
        deleteWrapper.lt(Conversation::getUpdateTime, expireTime);
        int deletedConversations = conversationMapper.delete(deleteWrapper);

        log.info("过期会话清理完成，删除 {} 条会话记录，{} 条消息", deletedConversations, deletedMessages);

        return deletedConversations;
    }

    /**
     * 获取过期会话数量
     */
    public long countExpiredSessions(int expireHours) {
        LocalDateTime expireTime = LocalDateTime.now().minusHours(expireHours);

        LambdaQueryWrapper<Conversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.lt(Conversation::getUpdateTime, expireTime);

        return conversationMapper.selectCount(wrapper);
    }

    /**
     * 获取活跃会话数量
     */
    public long countActiveSessions(int activeHours) {
        LocalDateTime activeTime = LocalDateTime.now().minusHours(activeHours);

        LambdaQueryWrapper<Conversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.ge(Conversation::getUpdateTime, activeTime);

        return conversationMapper.selectCount(wrapper);
    }

    /**
     * 获取存储统计信息
     */
    public StorageStats getStorageStats() {
        Long totalConversations = conversationMapper.selectCount(null);
        Long totalMessages = messageMapper.selectCount(null);

        return new StorageStats(totalConversations, totalMessages);
    }

    /**
     * 存储统计信息
     */
    public static class StorageStats {
        private final long totalConversations;
        private final long totalMessages;

        public StorageStats(long totalConversations, long totalMessages) {
            this.totalConversations = totalConversations;
            this.totalMessages = totalMessages;
        }

        public long getTotalConversations() {
            return totalConversations;
        }

        public long getTotalMessages() {
            return totalMessages;
        }
    }

    /**
     * 转换数据库消息为 Spring AI Message
     */
    private Message convertToMessage(ConversationMessage dbMsg) {
        String role = dbMsg.getRole();
        String content = dbMsg.getContent();

        return switch (role.toLowerCase()) {
            case "user" -> new UserMessage(content);
            case "assistant" -> new AssistantMessage(content);
            case "system" -> new SystemMessage(content);
            default -> new UserMessage(content);
        };
    }

    /**
     * 转换 Spring AI Message 为数据库消息
     */
    private ConversationMessage convertToDbMessage(String sessionId, Message message) {
        ConversationMessage dbMsg = new ConversationMessage();
        dbMsg.setConversationId(sessionId);
        dbMsg.setContent(message.getText());

        if (message instanceof UserMessage) {
            dbMsg.setRole("user");
        } else if (message instanceof AssistantMessage) {
            dbMsg.setRole("assistant");
        } else if (message instanceof SystemMessage) {
            dbMsg.setRole("system");
        } else {
            dbMsg.setRole("user");
        }

        return dbMsg;
    }

    /**
     * 更新会话记录
     */
    private void updateConversation(String sessionId, List<Message> messages) {
        LambdaQueryWrapper<Conversation> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Conversation::getConversationId, sessionId);

        Conversation conversation = conversationMapper.selectOne(wrapper);

        if (conversation == null) {
            // 创建新会话
            conversation = new Conversation();
            conversation.setConversationId(sessionId);
            conversation.setMessageCount(messages.size());
            if (!messages.isEmpty()) {
                Message lastMsg = messages.get(messages.size() - 1);
                conversation.setLastMessage(truncate(lastMsg.getText(), 500));
            }
            conversationMapper.insert(conversation);
        } else {
            // 更新现有会话
            conversation.setMessageCount(messages.size());
            if (!messages.isEmpty()) {
                Message lastMsg = messages.get(messages.size() - 1);
                conversation.setLastMessage(truncate(lastMsg.getText(), 500));
            }
            conversationMapper.updateById(conversation);
        }
    }

    /**
     * 截断字符串
     */
    private String truncate(String str, int maxLength) {
        if (str == null) {
            return null;
        }
        return str.length() > maxLength ? str.substring(0, maxLength) : str;
    }
}
