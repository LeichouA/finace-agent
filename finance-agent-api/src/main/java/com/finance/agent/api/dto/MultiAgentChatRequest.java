package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 澶?Agent 瀵硅瘽璇锋眰
 */
@Data
@Schema(description = "澶?Agent 瀵硅瘽璇锋眰")
public class MultiAgentChatRequest {

    @Schema(description = "浼氳瘽ID锛岀敤浜庣淮鎶ゅ璇濅笂涓嬫枃锛岄娆″璇濆彲涓嶄紶")
    private String conversationId;

    @Schema(description = "鐢ㄦ埛娑堟伅", required = true, example = "甯垜鐢熸垚鏀跺埌鎶曡祫娆?0涓囩殑鍑瘉锛屽苟瀹℃牳鏄惁鍚堣")
    private String message;

    @Schema(description = "Compatibility field. Unified intelligent routing is always used and this field is ignored.", allowableValues = {"voucher", "report", "tax", "query", "audit"})
    private String agentType;
}

