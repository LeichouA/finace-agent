package com.finance.agent.service.agent.grounding;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A structured data-quality finding for grounded financial analysis.
 */
public record FinancialDataQualityCheck(
        String code,
        Severity severity,
        String message,
        Map<String, Object> metadata
) {

    public enum Severity {
        OK,
        WARN,
        BLOCKER
    }

    public static FinancialDataQualityCheck ok(String code, String message, Map<String, Object> metadata) {
        return new FinancialDataQualityCheck(code, Severity.OK, message, metadata);
    }

    public static FinancialDataQualityCheck warn(String code, String message, Map<String, Object> metadata) {
        return new FinancialDataQualityCheck(code, Severity.WARN, message, metadata);
    }

    public static FinancialDataQualityCheck blocker(String code, String message, Map<String, Object> metadata) {
        return new FinancialDataQualityCheck(code, Severity.BLOCKER, message, metadata);
    }

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("code", code);
        map.put("severity", severity.name());
        map.put("message", message);
        map.put("metadata", metadata == null ? Map.of() : metadata);
        return map;
    }
}
