package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 科目余额查询请求
 */
@Data
@Schema(description = "科目余额查询请求")
public class AccountBalanceQuery {
    
    @Schema(description = "科目编码，为空则查询全部")
    private String accountCode;
    
    @Schema(description = "科目级别，1-5")
    private Integer level;
    
    @Schema(description = "会计期间", example = "2024-01")
    private String period;
    
    @Schema(description = "是否包含未过账凭证")
    private Boolean includeUnposted = false;
}
