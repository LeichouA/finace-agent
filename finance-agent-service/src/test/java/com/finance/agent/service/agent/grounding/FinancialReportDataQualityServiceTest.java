package com.finance.agent.service.agent.grounding;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FinancialReportDataQualityServiceTest {

    private final FinancialReportDataQualityService service = new FinancialReportDataQualityService();

    @Test
    void noAccountBalanceRowsAreBlocking() {
        List<FinancialDataQualityCheck> checks = service.assess(
                false,
                0,
                0,
                0,
                Map.of()
        );

        assertThat(service.riskLevel(checks)).isEqualTo("HIGH");
        assertThat(service.needHumanReview(checks)).isTrue();
        assertThat(checks)
                .anyMatch(check -> check.code().equals("SOURCE_ROWS_PRESENT")
                        && check.severity() == FinancialDataQualityCheck.Severity.BLOCKER);
    }

    @Test
    void balancedDataWithVouchersIsLowRisk() {
        List<FinancialDataQualityCheck> checks = service.assess(
                true,
                8,
                3,
                8,
                Map.of(
                        "balanceCheckDiff", BigDecimal.ZERO,
                        "revenue", new BigDecimal("100.00"),
                        "expense", new BigDecimal("60.00")
                )
        );

        assertThat(service.riskLevel(checks)).isEqualTo("LOW");
        assertThat(service.needHumanReview(checks)).isFalse();
    }
}
