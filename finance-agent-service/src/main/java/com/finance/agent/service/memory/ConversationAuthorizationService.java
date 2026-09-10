package com.finance.agent.service.memory;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finance.agent.core.security.TenantAuthorizationException;
import com.finance.agent.core.security.TenantExecutionContext;
import com.finance.agent.service.memory.entity.Conversation;
import com.finance.agent.service.memory.entity.ConversationAcl;
import com.finance.agent.service.memory.mapper.ConversationAclMapper;
import com.finance.agent.service.memory.mapper.ConversationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side object authorization for creating, reading, continuing and cancelling conversations.
 * Looking up a conversation always includes the tenant and active ledger before ownership/ACL tests.
 */
@Service
@RequiredArgsConstructor
public class ConversationAuthorizationService {

    private static final Set<String> CONTINUE_LEVELS = Set.of("CONTINUE", "MANAGE");
    private static final Set<String> CANCEL_LEVELS = Set.of("CANCEL", "MANAGE");

    private final ConversationMapper conversationMapper;
    private final ConversationAclMapper conversationAclMapper;

    @Transactional
    public String resolveForChat(TenantExecutionContext context, String requestedConversationId) {
        if (requestedConversationId == null || requestedConversationId.isBlank()) {
            context.requirePermission("conversation:create");
            return create(context).getConversationId();
        }

        context.requirePermission("conversation:read");
        Conversation conversation = loadInActiveScope(context, requestedConversationId);
        if (!isOwner(context, conversation) && !hasAcl(context, conversation, CONTINUE_LEVELS)) {
            throw notFound("conversation:read");
        }
        return conversation.getConversationId();
    }

    public void requireCancel(TenantExecutionContext context, String conversationId) {
        context.requirePermission("conversation:cancel");
        Conversation conversation = loadInActiveScope(context, conversationId);
        boolean canCancelAny = context.hasPermission("conversation:cancel:any");
        if (!isOwner(context, conversation)
                && !canCancelAny
                && !hasAcl(context, conversation, CANCEL_LEVELS)) {
            throw notFound("conversation:cancel");
        }
    }

    public Conversation requireReadable(TenantExecutionContext context, String conversationId) {
        context.requirePermission("conversation:read");
        Conversation conversation = loadInActiveScope(context, conversationId);
        if (!isOwner(context, conversation) && !hasAcl(context, conversation, Set.of("READ", "CONTINUE", "CANCEL", "MANAGE"))) {
            throw notFound("conversation:read");
        }
        return conversation;
    }

    private Conversation create(TenantExecutionContext context) {
        Conversation conversation = new Conversation();
        conversation.setTenantId(context.tenantId());
        conversation.setConversationId(UUID.randomUUID().toString());
        conversation.setOwnerMemberId(context.membershipId());
        conversation.setLegalEntityId(context.legalEntityId());
        conversation.setLedgerId(context.ledgerId());
        conversation.setVisibility("PRIVATE");
        conversation.setStatus("ACTIVE");
        conversation.setMessageCount(0);
        conversation.setVersion(0L);
        conversationMapper.insert(conversation);
        return conversation;
    }

    private Conversation loadInActiveScope(TenantExecutionContext context, String conversationId) {
        Conversation conversation = conversationMapper.selectOne(
                Wrappers.<Conversation>lambdaQuery()
                        .eq(Conversation::getTenantId, context.tenantId())
                        .eq(Conversation::getConversationId, conversationId)
                        .eq(Conversation::getLegalEntityId, context.legalEntityId())
                        .eq(Conversation::getLedgerId, context.ledgerId())
                        .eq(Conversation::getStatus, "ACTIVE")
                        .last("LIMIT 1"));
        if (conversation == null) {
            throw notFound("conversation:read");
        }
        return conversation;
    }

    private boolean isOwner(TenantExecutionContext context, Conversation conversation) {
        return conversation.getOwnerMemberId() != null
                && conversation.getOwnerMemberId() == context.membershipId();
    }

    private boolean hasAcl(
            TenantExecutionContext context,
            Conversation conversation,
            Set<String> acceptedLevels) {
        ConversationAcl acl = conversationAclMapper.selectOne(
                Wrappers.<ConversationAcl>lambdaQuery()
                        .eq(ConversationAcl::getTenantId, context.tenantId())
                        .eq(ConversationAcl::getConversationPk, conversation.getId())
                        .eq(ConversationAcl::getGranteeMemberId, context.membershipId())
                        .and(wrapper -> wrapper.isNull(ConversationAcl::getExpiresAt)
                                .or().gt(ConversationAcl::getExpiresAt, LocalDateTime.now()))
                        .last("LIMIT 1"));
        return acl != null && acceptedLevels.contains(acl.getAccessLevel());
    }

    private TenantAuthorizationException notFound(String action) {
        // Do not reveal whether the identifier belongs to another tenant or another member.
        return new TenantAuthorizationException("object_not_found", action);
    }
}
