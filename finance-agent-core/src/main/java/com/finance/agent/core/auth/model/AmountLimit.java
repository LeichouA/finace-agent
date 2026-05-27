package com.finance.agent.core.auth.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 金额权限限制
 *
 * 控制用户可操作的金额上限
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AmountLimit {

    /**
     * 单笔操作金额上限
     */
    private BigDecimal singleTransactionLimit;

    /**
     * 日累计金额上限
     */
    private BigDecimal dailyLimit;

    /**
     * 月累计金额上限
     */
    private BigDecimal monthlyLimit;

    /**
     * 凭证金额上限（单张凭证）
     */
    private BigDecimal voucherAmountLimit;

    /**
     * 审批金额上限（可审批的最大金额）
     */
    private BigDecimal approvalLimit;

    /**
     * 各业务类型的金额限制
     * key: 业务类型 (如: VOUCHER_CREATE, PAYMENT, TRANSFER)
     * value: 金额上限
     */
    @Builder.Default
    private Map<String, BigDecimal> businessLimits = new HashMap<>();

    /**
     * 是否需要审批（低于此金额无需审批）
     */
    private BigDecimal approvalThreshold;

    /**
     * 业务类型枚举
     */
    public enum BusinessType {
        VOUCHER_CREATE("凭证生成"),
        VOUCHER_DELETE("凭证删除"),
        PAYMENT("付款"),
        TRANSFER("转账"),
        EXPENSE("费用报销");

        private final String label;

        BusinessType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 创建无限制的金额权限
     */
    public static AmountLimit unlimited() {
        return AmountLimit.builder()
                .singleTransactionLimit(null)
                .dailyLimit(null)
                .monthlyLimit(null)
                .build();
    }

    /**
     * 创建默认金额权限（单笔10万，日累计50万）
     */
    public static AmountLimit defaults() {
        return AmountLimit.builder()
                .singleTransactionLimit(new BigDecimal("100000"))
                .dailyLimit(new BigDecimal("500000"))
                .monthlyLimit(new BigDecimal("5000000"))
                .voucherAmountLimit(new BigDecimal("100000"))
                .approvalThreshold(new BigDecimal("50000"))
                .build();
    }

    /**
     * 检查金额是否在单笔限额内
     */
    public boolean isWithinSingleLimit(BigDecimal amount) {
        if (singleTransactionLimit == null) {
            return true;
        }
        return amount.compareTo(singleTransactionLimit) <= 0;
    }

    /**
     * 检查金额是否需要审批
     */
    public boolean needsApproval(BigDecimal amount) {
        if (approvalThreshold == null) {
            return false;
        }
        return amount.compareTo(approvalThreshold) > 0;
    }

    /**
     * 检查是否有权审批指定金额
     */
    public boolean canApprove(BigDecimal amount) {
        if (approvalLimit == null) {
            return false;
        }
        return amount.compareTo(approvalLimit) <= 0;
    }

    /**
     * 获取业务类型限额
     */
    public BigDecimal getBusinessLimit(String businessType) {
        return businessLimits.get(businessType);
    }

    /**
     * 设置业务类型限额
     */
    public void setBusinessLimit(String businessType, BigDecimal limit) {
        if (businessLimits == null) {
            businessLimits = new HashMap<>();
        }
        businessLimits.put(businessType, limit);
    }
}
