package com.finance.agent.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 科目余额实体
 */
@Data
@TableName("fa_account_balance")
public class AccountBalance {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 科目ID
     */
    private Long accountId;
    
    /**
     * 科目编码
     */
    private String accountCode;
    
    /**
     * 会计期间
     */
    private String period;
    
    /**
     * 期初余额
     */
    private BigDecimal openingBalance;
    
    /**
     * 本期借方发生额
     */
    private BigDecimal periodDebit;
    
    /**
     * 本期贷方发生额
     */
    private BigDecimal periodCredit;
    
    /**
     * 期末余额
     */
    private BigDecimal closingBalance;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
