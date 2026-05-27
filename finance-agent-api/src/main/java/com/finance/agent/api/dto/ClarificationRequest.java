package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 澄清请求
 */
@Data
@Schema(description = "澄清请求")
public class ClarificationRequest {

    @NotBlank(message = "回答不能为空")
    @Schema(description = "用户澄清回答", example = "金额是50万，来源是张三", required = true)
    private String answer;
}
