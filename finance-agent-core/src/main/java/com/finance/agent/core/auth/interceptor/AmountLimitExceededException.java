package com.finance.agent.core.auth.interceptor;

import java.math.BigDecimal;

/**
 * 金额限制超出异常
 */
public class AmountLimitExceededException extends RuntimeException {

    private final BigDecimal amount;
    private final BigDecimal limit;

    public AmountLimitExceededException(String message, BigDecimal amount, BigDecimal limit) {
        super(message);
        this.amount = amount;
        this.limit = limit;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getLimit() {
        return limit;
    }
}
