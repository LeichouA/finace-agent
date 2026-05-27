package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import jakarta.validation.constraints.NotBlank;

/**
 * 审批请求
 */
@Data
@Schema(description = "审批请求")
public class ApprovalRequest {

    @NotBlank(message = "审批人不能为空")
    @Schema(description = "审批人", example = "财务主管", required = true)
    private String approver;

    @Schema(description = "审批意见", example = "审核通过")
    private String comment;

    @Schema(description = "是否通过", example = "true")
    private boolean approved = true;
}
