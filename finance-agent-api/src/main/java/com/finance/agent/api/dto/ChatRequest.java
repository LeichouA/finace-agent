package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 对话请求DTO
 */
@Data
@Schema(description = "对话请求")
public class ChatRequest {
    
    @Schema(description = "会话ID，首次对话可为空")
    private String conversationId;
    
    @Schema(description = "用户消息", example = "帮我生成一张收到投资款100万的凭证")
    private String message;
    
    @Schema(description = "是否流式输出")
    private Boolean stream = false;
}
