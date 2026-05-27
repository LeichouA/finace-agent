package com.finance.agent.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 凭证分录实体
 */
@Data
@TableName("fa_voucher_entry")
public class VoucherEntry {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 凭证ID
     */
    private Long voucherId;
    
    /**
     * 科目ID
     */
    private Long accountId;
    
    /**
     * 科目编码
     */
    private String accountCode;
    
    /**
     * 摘要
     */
    private String summary;
    
    /**
     * 借方金额
     */
    private BigDecimal debit;
    
    /**
     * 贷方金额
     */
    private BigDecimal credit;
    
    /**
     * 辅助核算信息(JSON格式)
     */
    private String auxiliary;
    
    /**
     * 行号
     */
    private Integer lineNo;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
}
