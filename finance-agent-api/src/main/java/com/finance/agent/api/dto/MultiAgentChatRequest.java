package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * Request body for the SSE stream chat endpoint.
 */
@Data
@Schema(description = "Multi-agent stream chat request")
public class MultiAgentChatRequest {

    @Schema(description = "Conversation ID. A new one is generated when omitted.")
    @Size(max = 128, message = "conversationId must be no longer than 128 characters")
    private String conversationId;

    @Schema(description = "User message", requiredMode = Schema.RequiredMode.REQUIRED)
    @NotBlank(message = "message is required")
    @Size(max = 4000, message = "message must be no longer than 4000 characters")
    private String message;

    @Schema(description = "Compatibility field. Unified intelligent routing is always used and this field is ignored.",
            allowableValues = {"voucher", "report", "tax", "query", "audit"})
    @Pattern(regexp = "^(|voucher|report|tax|query|audit|vendor|router)$",
            message = "agentType must be one of voucher, report, tax, query, audit, vendor, router")
    private String agentType;
}
