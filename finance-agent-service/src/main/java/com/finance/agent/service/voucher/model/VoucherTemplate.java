package com.finance.agent.service.voucher.model;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * 凭证模板
 */
@Data
public class VoucherTemplate {
    
    private String id;
    
    /**
     * 模板名称
     */
    private String name;
    
    /**
     * 业务类型编码
     */
    private String businessType;
    
    /**
     * 触发关键词
     */
    private List<String> keywords;
    
    /**
     * 分录模板
     */
    private List<TemplateEntry> entries;
    
    /**
     * 分录模板项
     */
    @Data
    public static class TemplateEntry {
        
        /**
         * 科目编码
         */
        private String accountCode;
        
        /**
         * 科目名称
         */
        private String accountName;
        
        /**
         * 方向：debit-借, credit-贷
         */
        private String direction;
        
        /**
         * 金额表达式：amount-全额, amount*0.09-计算税额等
         */
        private String amountExpr;
        
        /**
         * 摘要模板，支持变量：{counterparty}, {amount}, {date}
         */
        private String summaryTemplate;
    }
}
