package com.finance.agent.service.memory.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.finance.agent.service.memory.entity.Conversation;
import org.apache.ibatis.annotations.Mapper;

/**
 * 会话 Mapper
 */
@Mapper
public interface ConversationMapper extends BaseMapper<Conversation> {
}
