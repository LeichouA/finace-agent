package com.finance.agent.service.memory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.agent.service.memory.entity.ConversationMessage;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会话消息 Mapper
 */
@Mapper
public interface ConversationMessageMapper extends BaseMapper<ConversationMessage> {
}
