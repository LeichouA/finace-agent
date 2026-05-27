package com.finance.agent.service.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 会计凭证实体
 */
@Data
@TableName("fa_voucher")
public class Voucher {
    
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 凭证号
     */
    private String voucherNo;
    
    /**
     * 凭证日期
     */
    private LocalDate voucherDate;
    
    /**
     * 会计期间
     */
    private String period;
    
    /**
     * 凭证来源：manual-手动, ai_generated-AI生成, import-导入
     */
    private String sourceType;
    
    /**
     * 状态：draft-草稿, posted-已过账, voided-已作废
     */
    private String status;
    
    /**
     * 附件数量
     */
    private Integer attachmentCount;
    
    /**
     * 备注
     */
    private String remark;
    
    /**
     * 借方合计
     */
    private BigDecimal debitTotal;
    
    /**
     * 贷方合计
     */
    private BigDecimal creditTotal;
    
    /**
     * 创建人
     */
    private String createBy;
    
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}
