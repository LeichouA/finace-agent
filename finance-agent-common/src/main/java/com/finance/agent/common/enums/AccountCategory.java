package com.finance.agent.common.enums;

import lombok.Getter;

/**
 * 科目类别枚举
 */
@Getter
public enum AccountCategory {
    
    ASSET("asset", "资产"),
    LIABILITY("liability", "负债"),
    EQUITY("equity", "所有者权益"),
    INCOME("income", "收入"),
    EXPENSE("expense", "费用");
    
    private final String code;
    private final String desc;
    
    AccountCategory(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
