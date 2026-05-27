package com.finance.agent.service.voucher.model;

import lombok.Data;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * 智能生成的凭证预览结果
 */
@Data
public class VoucherPreview {
    
    /**
     * 凭证号(预生成)
     */
    private String voucherNo;
    
    /**
     * 凭证日期
     */
    private String voucherDate;
    
    /**
     * 会计期间
     */
    private String period;
    
    /**
     * 凭证来源
     */
    private String sourceType = "ai_generated";
    
    /**
     * 借方合计
     */
    private BigDecimal debitTotal;
    
    /**
     * 贷方合计
     */
    private BigDecimal creditTotal;
    
    /**
     * 分录列表
     */
    private List<EntryPreview> entries = new ArrayList<>();
    
    /**
     * 匹配的模板名称
     */
    private String matchedTemplate;
    
    /**
     * 整体置信度
     */
    private double confidence;
    
    /**
     * 建议/提示信息
     */
    private List<String> suggestions = new ArrayList<>();
    
    /**
     * 分录预览
     */
    @Data
    public static class EntryPreview {
        
        private String accountCode;
        
        private String accountName;
        
        private BigDecimal debit;
        
        private BigDecimal credit;
        
        private String summary;
        
        /**
         * 置信度
         */
        private double confidence;
    }
}
