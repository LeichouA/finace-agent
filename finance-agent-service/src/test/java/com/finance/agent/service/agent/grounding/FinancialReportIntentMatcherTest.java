package com.finance.agent.service.agent.grounding;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.assertj.core.api.Assertions.assertThat;

class FinancialReportIntentMatcherTest {

    private final FinancialReportIntentMatcher matcher = new FinancialReportIntentMatcher();

    @Test
    void detectsFinancialReportDataAnalysis() {
        assertThat(matcher.isFinancialReportDataRequest("二月份财报数据分析")).isTrue();
        assertThat(matcher.isFinancialReportDataRequest("查询2026年2月利润表")).isTrue();
        assertThat(matcher.isFinancialReportDataRequest("什么是财报")).isFalse();
    }

    @Test
    void resolvesChineseMonthWithCurrentYear() {
        assertThat(matcher.resolvePeriod("二月份财报数据分析", YearMonth.of(2026, 5)))
                .contains("2026-02");
        assertThat(matcher.resolvePeriod("去年二月财务数据分析", YearMonth.of(2026, 5)))
                .contains("2025-02");
    }

    @Test
    void normalizesExplicitYearMonth() {
        assertThat(matcher.normalizePeriod("分析 2026年2月 财报")).contains("2026-02");
        assertThat(matcher.normalizePeriod("2026-13")).isEmpty();
    }
}
