package com.finance.agent.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 对话响应VO
 */
@Data
@Schema(description = "对话响应")
public class ChatResponse {
    
    @Schema(description = "会话ID")
    private String conversationId;
    
    @Schema(description = "AI回复内容")
    private String content;
    
    @Schema(description = "意图类型：voucher-生成凭证, query-查询, report-报表, analysis-分析, chat-闲聊")
    private String intentType;
    
    @Schema(description = "是否需要执行工具")
    private Boolean needExecute;
    
    @Schema(description = "工具执行结果")
    private Object toolResult;
    
    @Schema(description = "是否对话结束")
    private Boolean finished = true;
}
