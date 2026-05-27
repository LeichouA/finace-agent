package com.finance.agent.core.agent;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Heuristic parser for vendor gross-profit related user requests.
 */
public final class VendorQuerySpecParser {

    private static final Pattern PERIOD_PATTERN = Pattern.compile(
            "(20\\d{2})\\s*[-/年.]\\s*(0?[1-9]|1[0-2])\\s*(?:月|月份)?");
    private static final Pattern MONTH_ONLY_PATTERN = Pattern.compile("(?<!\\d)(0?[1-9]|1[0-2])\\s*月(?:份)?");
    private static final Pattern SUPPLIER_ID_PATTERN = Pattern.compile(
            "(?:supplier\\s*id|供应商\\s*id|供应商ID|供应商id|供应商)\\s*[:：#]?\\s*(\\d{1,8})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TOPN_PATTERN = Pattern.compile("(?:top\\s*|前\\s*)(\\d{1,3})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern SUPPLIER_NAME_PATTERN = Pattern.compile(
            "(?:供应商|supplier)\\s*[:：#]?\\s*([\\p{IsHan}A-Za-z0-9_-]{2,30})",
            Pattern.CASE_INSENSITIVE);

    private static final String KEY_LAST_VENDOR_PERIOD = "last_vendor_period";
    private static final String KEY_LAST_SUPPLIER_ID = "last_supplier_id";
    private static final String KEY_LAST_SUPPLIER_NAME = "last_supplier_name";

    private VendorQuerySpecParser() {
    }

    public static VendorQuerySpec parse(String userMessage, SessionData sessionData) {
        VendorQuerySpec spec = new VendorQuerySpec();
        if (userMessage == null || userMessage.isBlank()) {
            applySessionFallback(spec, sessionData);
            return spec;
        }

        String normalized = userMessage.trim();
        String lower = normalized.toLowerCase(Locale.ROOT);

        boolean hasHalfMonthKeyword = containsAny(lower,
                "半月", "上半月", "下半月", "上旬", "下旬", "前半月", "后半月", "前15", "后15");
        boolean hasAnomalyKeyword = containsAny(lower,
                "异常", "低毛利", "波动", "top", "预警", "排名");

        String supplierName = extractSupplierName(normalized);
        Integer supplierId = extractSupplierId(normalized);
        if (supplierId != null) {
            spec.setSupplierId(supplierId);
        }
        if (supplierName != null) {
            spec.setSupplierName(supplierName);
        }

        String period = extractPeriod(normalized, sessionData);
        spec.setCostPeriod(period);
        spec.setTopN(extractTopN(normalized));

        if (hasHalfMonthKeyword && spec.hasSupplier()) {
            spec.setAnalysisType(VendorQuerySpec.AnalysisType.SUPPLIER_HALF_MONTH);
        } else if (hasHalfMonthKeyword) {
            spec.setAnalysisType(VendorQuerySpec.AnalysisType.HALF_MONTH);
        } else if (hasAnomalyKeyword) {
            spec.setAnalysisType(VendorQuerySpec.AnalysisType.ANOMALY);
        } else if (spec.hasSupplier()) {
            spec.setAnalysisType(VendorQuerySpec.AnalysisType.SUPPLIER_DETAIL);
        } else {
            spec.setAnalysisType(VendorQuerySpec.AnalysisType.OVERVIEW);
        }

        applySessionFallback(spec, sessionData);
        return spec;
    }

    public static String buildAgentHint(VendorQuerySpec spec) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n\n[供应商分析任务约束]\n");
        sb.append("- 分析类型: ").append(spec.getAnalysisType()).append('\n');
        sb.append("- 建议优先调用工具: ").append(spec.suggestedTool()).append('\n');
        if (spec.getCostPeriod() != null && !spec.getCostPeriod().isBlank()) {
            sb.append("- 账期: ").append(spec.getCostPeriod()).append('\n');
        } else {
            sb.append("- 账期: 空（请使用最新账期）\n");
        }
        if (spec.getSupplierId() != null) {
            sb.append("- 供应商ID: ").append(spec.getSupplierId()).append('\n');
        } else if (spec.getSupplierName() != null && !spec.getSupplierName().isBlank()) {
            sb.append("- 供应商名称: ").append(spec.getSupplierName()).append('\n');
        }
        if (spec.getTopN() != null) {
            sb.append("- TopN: ").append(spec.getTopN()).append('\n');
        }
        sb.append("- 邮件动作: 若用户明确要求“发邮箱/发邮件/发送邮件”，必须调用对应邮件发送工具；")
                .append("未提供收件人时请传空字符串以使用默认收件人。\n");
        sb.append("- 输出格式: 结论 + 关键指标 + 异常点 + 建议动作 + 证据字段\n");
        return sb.toString();
    }

    private static void applySessionFallback(VendorQuerySpec spec, SessionData sessionData) {
        if (sessionData == null) {
            return;
        }
        Map<String, Object> sharedData = sessionData.getSharedData();
        if (sharedData == null || sharedData.isEmpty()) {
            return;
        }

        if ((spec.getCostPeriod() == null || spec.getCostPeriod().isBlank()) && sharedData.get(KEY_LAST_VENDOR_PERIOD) != null) {
            spec.setCostPeriod(String.valueOf(sharedData.get(KEY_LAST_VENDOR_PERIOD)));
        }

        if (!spec.hasSupplier()) {
            Object savedId = sharedData.get(KEY_LAST_SUPPLIER_ID);
            if (savedId != null) {
                try {
                    spec.setSupplierId(Integer.parseInt(String.valueOf(savedId)));
                } catch (NumberFormatException ignore) {
                    // ignore invalid cached value
                }
            }
            if (!spec.hasSupplier() && sharedData.get(KEY_LAST_SUPPLIER_NAME) != null) {
                spec.setSupplierName(String.valueOf(sharedData.get(KEY_LAST_SUPPLIER_NAME)));
            }
        }
    }

    private static String extractPeriod(String text, SessionData sessionData) {
        Matcher fullMatcher = PERIOD_PATTERN.matcher(text);
        if (fullMatcher.find()) {
            return normalizePeriod(fullMatcher.group(1), fullMatcher.group(2));
        }

        Matcher monthOnlyMatcher = MONTH_ONLY_PATTERN.matcher(text);
        if (!monthOnlyMatcher.find()) {
            return null;
        }

        String month = monthOnlyMatcher.group(1);
        int inferredYear = inferYearForMonth(month, sessionData);
        return normalizePeriod(String.valueOf(inferredYear), month);
    }

    private static int inferYearForMonth(String monthText, SessionData sessionData) {
        int month = parseMonth(monthText);
        if (month <= 0) {
            return LocalDate.now().getYear();
        }

        Integer sessionYear = extractYearFromSession(sessionData);
        if (sessionYear != null) {
            return sessionYear;
        }

        LocalDate now = LocalDate.now();
        if (month > now.getMonthValue() + 1) {
            return now.getYear() - 1;
        }
        return now.getYear();
    }

    private static Integer extractYearFromSession(SessionData sessionData) {
        if (sessionData == null || sessionData.getSharedData() == null) {
            return null;
        }
        Object cached = sessionData.getSharedData().get(KEY_LAST_VENDOR_PERIOD);
        if (cached == null) {
            return null;
        }
        Matcher matcher = Pattern.compile("^(20\\d{2})-(0?[1-9]|1[0-2])$").matcher(String.valueOf(cached));
        if (!matcher.find()) {
            return null;
        }
        return Integer.parseInt(matcher.group(1));
    }

    private static int parseMonth(String monthText) {
        try {
            return Integer.parseInt(monthText);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static String normalizePeriod(String yearText, String monthText) {
        String month = monthText;
        if (month.length() == 1) {
            month = "0" + month;
        }
        return yearText + "-" + month;
    }

    private static Integer extractSupplierId(String text) {
        Matcher matcher = SUPPLIER_ID_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer extractTopN(String text) {
        Matcher matcher = TOPN_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String extractSupplierName(String text) {
        Matcher matcher = SUPPLIER_NAME_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        String value = matcher.group(1);
        if (value == null) {
            return null;
        }
        String candidate = value.trim();
        if (candidate.isEmpty()) {
            return null;
        }
        if (candidate.matches("\\d+")) {
            return null;
        }

        String lower = candidate.toLowerCase(Locale.ROOT);
        if (lower.contains("毛利") || lower.contains("销售") || lower.contains("分析") || lower.contains("排名")) {
            return null;
        }

        // 裁剪“供应商xxx在2026-02...”这类短语中的尾部信息
        String normalized = candidate.replaceAll("(在|于|的).*$", "").trim();
        if (normalized.isEmpty()) {
            return null;
        }
        return normalized;
    }

    private static boolean containsAny(String text, String... keywords) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
