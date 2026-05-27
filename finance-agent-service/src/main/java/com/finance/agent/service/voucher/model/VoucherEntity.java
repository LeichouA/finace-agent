package com.finance.agent.service.voucher.model;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 从自然语言中抽取的凭证实体
 */
@Data
public class VoucherEntity {
    
    /**
     * 金额
     */
    private BigDecimal amount;
    
    /**
     * 日期
     */
    private LocalDate date;
    
    /**
     * 业务类型
     */
    private String businessType;
    
    /**
     * 对方单位/人
     */
    private String counterparty;
    
    /**
     * 银行账户
     */
    private String bankAccount;
    
    /**
     * 摘要
     */
    private String summary;
    
    /**
     * 关键词列表
     */
    private List<String> keywords = new ArrayList<>();
    
    /**
     * 原始描述
     */
    private String originalDescription;
    
    /**
     * 置信度 0-1
     */
    private double confidence;
}
