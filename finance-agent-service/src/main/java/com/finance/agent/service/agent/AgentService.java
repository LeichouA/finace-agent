package com.finance.agent.service.agent;

import com.finance.agent.api.dto.ChatRequest;
import com.finance.agent.api.vo.ChatResponse;
import com.finance.agent.core.agent.FinanceAgent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 智能体服务
 *
 * 封装 FinanceAgent，提供对话能力
 * FinanceAgent 已基于 Spring AI ChatClient 构建，自带工具调用和记忆管理
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AgentService {

    private final FinanceAgent financeAgent;

    public ChatResponse chat(ChatRequest request) {
        String conversationId = request.getConversationId();
        if (conversationId == null || conversationId.isEmpty()) {
            conversationId = UUID.randomUUID().toString();
        }

        log.info("收到对话请求, conversationId: {}, message: {}", conversationId, request.getMessage());

        try {
            String response = financeAgent.execute(conversationId, request.getMessage());

            ChatResponse chatResponse = new ChatResponse();
            chatResponse.setConversationId(conversationId);
            chatResponse.setContent(response);
            chatResponse.setFinished(true);
            chatResponse.setIntentType(detectIntent(request.getMessage()));

            return chatResponse;
        } catch (Exception e) {
            log.error("对话处理失败", e);
            ChatResponse errorResponse = new ChatResponse();
            errorResponse.setConversationId(conversationId);
            errorResponse.setContent("抱歉，处理您的请求时出现错误：" + e.getMessage());
            errorResponse.setFinished(true);
            return errorResponse;
        }
    }

    public void clearMemory(String conversationId) {
        log.info("已清除会话记忆: {}", conversationId);
    }

    private String detectIntent(String message) {
        String lowerMsg = message.toLowerCase();
        if (lowerMsg.contains("凭证") || lowerMsg.contains("分录") ||
            lowerMsg.contains("生成") && (lowerMsg.contains("借") || lowerMsg.contains("贷"))) return "voucher";
        if (lowerMsg.contains("余额") || lowerMsg.contains("查询") || lowerMsg.contains("账")) return "query";
        if (lowerMsg.contains("报表") || lowerMsg.contains("资产负债") || lowerMsg.contains("利润表")) return "report";
        if (lowerMsg.contains("分析") || lowerMsg.contains("情况")) return "analysis";
        return "chat";
    }
}
