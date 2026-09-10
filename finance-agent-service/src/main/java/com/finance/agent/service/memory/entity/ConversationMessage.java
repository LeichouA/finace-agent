package com.finance.agent.service.memory.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 会话消息实体
 *
 * 对应数据库表 fa_conversation_message
 */
@Data
@TableName("fa_conversation_message")
public class ConversationMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long tenantId;

    private Long conversationPk;

    /**
     * 会话ID
     */
    private String conversationId;

    private Long sequenceNo;

    private String runId;

    /**
     * 角色：user-用户, assistant-助手, system-系统
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 意图类型
     */
    private String intentType;

    /**
     * 调用的工具名称
     */
    private String toolName;

    /**
     * 工具参数(JSON)
     */
    private String toolArgs;

    /**
     * 工具执行结果(JSON)
     */
    private String toolResult;

    private Long createdByMemberId;

    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
