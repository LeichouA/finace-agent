package com.finance.agent.common.enums;

import lombok.Getter;

/**
 * 凭证状态枚举
 */
@Getter
public enum VoucherStatus {
    
    DRAFT("draft", "草稿"),
    POSTED("posted", "已过账"),
    VOIDED("voided", "已作废");
    
    private final String code;
    private final String desc;
    
    VoucherStatus(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
