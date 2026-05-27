package com.finance.agent.common.enums;

import lombok.Getter;

/**
 * 凭证来源枚举
 */
@Getter
public enum VoucherSource {
    
    MANUAL("manual", "手动录入"),
    AI_GENERATED("ai_generated", "AI生成"),
    IMPORT("import", "接口导入"),
    INVOICE_OCR("invoice_ocr", "发票识别");
    
    private final String code;
    private final String desc;
    
    VoucherSource(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }
}
