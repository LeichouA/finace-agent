package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 工作流请求基类
 */
@Data
@Schema(description = "工作流请求基类")
public class WorkflowRequest {

    @Schema(description = "会话ID", example = "session-123")
    private String sessionId;

    @NotBlank(message = "用户输入不能为空")
    @Schema(description = "用户输入", example = "今天收到张三投资款100万", required = true)
    private String userInput;
}
