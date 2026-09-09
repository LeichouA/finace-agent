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

    @Schema(description = "Compatibility field. Only the vendor agent is enabled.",
            allowableValues = {"vendor"})
    @Pattern(regexp = "^(|vendor)$", message = "agentType must be vendor")
    private String agentType;
}
