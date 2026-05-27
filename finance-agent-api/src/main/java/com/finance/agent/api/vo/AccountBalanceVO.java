package com.finance.agent.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 科目余额VO
 */
@Data
@Schema(description = "科目余额")
public class AccountBalanceVO {
    
    @Schema(description = "科目编码")
    private String accountCode;
    
    @Schema(description = "科目名称")
    private String accountName;
    
    @Schema(description = "科目类别")
    private String category;
    
    @Schema(description = "科目级别")
    private Integer level;
    
    @Schema(description = "期初余额")
    private BigDecimal openingBalance;
    
    @Schema(description = "本期借方发生额")
    private BigDecimal periodDebit;
    
    @Schema(description = "本期贷方发生额")
    private BigDecimal periodCredit;
    
    @Schema(description = "期末余额")
    private BigDecimal closingBalance;
    
    @Schema(description = "余额方向：debit-借方, credit-贷方")
    private String balanceDirection;
}
