package com.finance.agent.service.agent.grounding;

import org.springframework.stereotype.Component;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Detects database-grounded financial report requests and resolves accounting periods.
 */
@Component
public class FinancialReportIntentMatcher {

    private static final ZoneId CHINA_ZONE = ZoneId.of("Asia/Shanghai");
    private static final Pattern YEAR_MONTH_PATTERN =
            Pattern.compile("((?:19|20)\\d{2})\\s*[-年/]\\s*(\\d{1,2})\\s*(?:月)?");
    private static final Pattern NUMERIC_MONTH_PATTERN =
            Pattern.compile("(?<!\\d)(\\d{1,2})\\s*(?:月|月份)");
    private static final Pattern CHINESE_MONTH_PATTERN =
            Pattern.compile("(?:(20\\d{2})\\s*年)?\\s*(十二|十一|十|九|八|七|六|五|四|三|二|一)\\s*(?:月|月份)");

    public boolean isFinancialReportDataRequest(String message) {
        if (message == null || message.isBlank()) {
            return false;
        }
        String text = message.toLowerCase();
        if (containsAny(text, "什么是", "如何做", "怎么做", "方法论", "教程")) {
            return false;
        }
        boolean reportDomain = containsAny(text,
                "财报", "财务报表", "报表数据", "财务数据", "利润表", "资产负债表", "现金流量表");
        boolean dataAction = containsAny(text, "分析", "查询", "生成", "查看", "看一下", "出", "数据");
        return reportDomain && dataAction;
    }

    public Optional<String> resolvePeriod(String message) {
        return resolvePeriod(message, YearMonth.now(CHINA_ZONE));
    }

    Optional<String> resolvePeriod(String message, YearMonth currentPeriod) {
        Optional<String> direct = normalizePeriod(message);
        if (direct.isPresent()) {
            return direct;
        }

        String text = message == null ? "" : message;
        if (text.contains("本月") || text.contains("这个月") || text.contains("当月")) {
            return Optional.of(currentPeriod.toString());
        }
        if (text.contains("上月") || text.contains("上个月")) {
            return Optional.of(currentPeriod.minusMonths(1).toString());
        }

        Integer year = null;
        if (text.contains("去年")) {
            year = currentPeriod.getYear() - 1;
        } else if (text.contains("今年")) {
            year = currentPeriod.getYear();
        }

        Matcher chinese = CHINESE_MONTH_PATTERN.matcher(text);
        if (chinese.find()) {
            if (chinese.group(1) != null) {
                year = Integer.parseInt(chinese.group(1));
            }
            int month = chineseMonth(chinese.group(2));
            return Optional.of(YearMonth.of(year == null ? currentPeriod.getYear() : year, month).toString());
        }

        Matcher numericMonth = NUMERIC_MONTH_PATTERN.matcher(text);
        if (numericMonth.find()) {
            int month = Integer.parseInt(numericMonth.group(1));
            if (month >= 1 && month <= 12) {
                return Optional.of(YearMonth.of(year == null ? currentPeriod.getYear() : year, month).toString());
            }
        }

        return Optional.empty();
    }

    public Optional<String> normalizePeriod(String value) {
        if (value == null || value.isBlank()) {
            return Optional.empty();
        }
        Matcher matcher = YEAR_MONTH_PATTERN.matcher(value);
        if (!matcher.find()) {
            return Optional.empty();
        }
        int year = Integer.parseInt(matcher.group(1));
        int month = Integer.parseInt(matcher.group(2));
        if (month < 1 || month > 12) {
            return Optional.empty();
        }
        return Optional.of(YearMonth.of(year, month).toString());
    }

    private boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    private int chineseMonth(String value) {
        return switch (value) {
            case "一" -> 1;
            case "二" -> 2;
            case "三" -> 3;
            case "四" -> 4;
            case "五" -> 5;
            case "六" -> 6;
            case "七" -> 7;
            case "八" -> 8;
            case "九" -> 9;
            case "十" -> 10;
            case "十一" -> 11;
            case "十二" -> 12;
            default -> throw new IllegalArgumentException("Unsupported month: " + value);
        };
    }
}
