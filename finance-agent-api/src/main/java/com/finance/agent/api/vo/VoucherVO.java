package com.finance.agent.api.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 凭证详情VO
 */
@Data
@Schema(description = "凭证详情")
public class VoucherVO {
    
    @Schema(description = "凭证ID")
    private Long id;
    
    @Schema(description = "凭证号")
    private String voucherNo;
    
    @Schema(description = "凭证日期")
    private LocalDate voucherDate;
    
    @Schema(description = "会计期间")
    private String period;
    
    @Schema(description = "凭证来源")
    private String sourceType;
    
    @Schema(description = "状态：draft-草稿, posted-已过账, voided-已作废")
    private String status;
    
    @Schema(description = "附件数量")
    private Integer attachmentCount;
    
    @Schema(description = "备注")
    private String remark;
    
    @Schema(description = "借方合计")
    private BigDecimal debitTotal;
    
    @Schema(description = "贷方合计")
    private BigDecimal creditTotal;
    
    @Schema(description = "创建时间")
    private LocalDateTime createTime;
    
    @Schema(description = "创建人")
    private String createBy;
    
    @Schema(description = "分录列表")
    private List<EntryVO> entries;
    
    @Data
    @Schema(description = "分录详情")
    public static class EntryVO {
        
        @Schema(description = "分录ID")
        private Long id;
        
        @Schema(description = "科目编码")
        private String accountCode;
        
        @Schema(description = "科目名称")
        private String accountName;
        
        @Schema(description = "借方金额")
        private BigDecimal debit;
        
        @Schema(description = "贷方金额")
        private BigDecimal credit;
        
        @Schema(description = "摘要")
        private String summary;
        
        @Schema(description = "辅助核算")
        private String auxiliary;
    }
}
