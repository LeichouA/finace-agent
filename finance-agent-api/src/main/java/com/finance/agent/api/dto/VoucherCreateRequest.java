package com.finance.agent.api.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 凭证创建请求DTO
 */
@Data
@Schema(description = "凭证创建请求")
public class VoucherCreateRequest {
    
    @Schema(description = "凭证日期", example = "2024-01-15")
    @NotNull(message = "凭证日期不能为空")
    private LocalDate voucherDate;
    
    @Schema(description = "会计期间", example = "2024-01")
    @NotBlank(message = "会计期间不能为空")
    private String period;
    
    @Schema(description = "凭证来源", example = "ai_generated")
    private String sourceType = "manual";
    
    @Schema(description = "附件数量")
    private Integer attachmentCount = 0;
    
    @Schema(description = "备注")
    private String remark;
    
    @Schema(description = "分录列表")
    @NotNull(message = "分录列表不能为空")
    private List<EntryItem> entries;
    
    @Data
    @Schema(description = "分录项")
    public static class EntryItem {
        
        @Schema(description = "科目编码", example = "1001")
        @NotBlank(message = "科目编码不能为空")
        private String accountCode;
        
        @Schema(description = "借方金额")
        private BigDecimal debit;
        
        @Schema(description = "贷方金额")
        private BigDecimal credit;
        
        @Schema(description = "摘要", example = "收到投资款")
        private String summary;
        
        @Schema(description = "辅助核算信息(JSON)")
        private String auxiliary;
    }
}
