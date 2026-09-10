package com.finance.agent.service.memory.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** Explicit object-level grants for a conversation inside one tenant. */
@Data
@TableName("fa_conversation_acl")
public class ConversationAcl {
    private Long tenantId;
    private Long conversationPk;
    private Long granteeMemberId;
    private String accessLevel;
    private Long grantedByMemberId;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
}
