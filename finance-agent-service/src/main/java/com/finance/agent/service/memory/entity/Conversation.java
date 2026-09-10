package com.finance.agent.service.memory.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话记录实体
 *
 * 对应数据库表 fa_conversation
 */
@Data
@TableName("fa_conversation")
public class Conversation {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** Security boundary. Never populated from an LLM or an unverified request body. */
    private Long tenantId;

    /**
     * 会话ID
     */
    private String conversationId;

    private Long ownerMemberId;

    private Long legalEntityId;

    private Long ledgerId;

    /**
     * 会话标题
     */
    private String title;

    private String visibility;

    private String status;

    /**
     * 消息数量
     */
    private Integer messageCount;

    /**
     * 最后一条消息
     */
    private String lastMessage;

    private Long version;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
