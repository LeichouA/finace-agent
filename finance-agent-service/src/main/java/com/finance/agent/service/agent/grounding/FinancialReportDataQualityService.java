package com.finance.agent.service.agent.grounding;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Applies deterministic data-quality rules before a financial analysis is trusted.
 */
@Service
public class FinancialReportDataQualityService {

    private static final BigDecimal BALANCE_TOLERANCE = new BigDecimal("0.01");

    public List<FinancialDataQualityCheck> assess(
            boolean dataAvailable,
            long accountBalanceRows,
            long voucherRows,
            long accountRows,
            Map<String, Object> metrics
    ) {
        List<FinancialDataQualityCheck> checks = new ArrayList<>();

        checks.add(accountBalanceRows > 0
                ? FinancialDataQualityCheck.ok(
                        "SOURCE_ROWS_PRESENT",
                        "Account balance source rows are available.",
                        Map.of("fa_account_balance", accountBalanceRows)
                )
                : FinancialDataQualityCheck.blocker(
                        "SOURCE_ROWS_PRESENT",
                        "No account balance source rows were found for the requested period.",
                        Map.of("fa_account_balance", accountBalanceRows)
                ));

        checks.add(voucherRows > 0
                ? FinancialDataQualityCheck.ok(
                        "VOUCHER_ROWS_PRESENT",
                        "Voucher rows are available for cross-checking.",
                        Map.of("fa_voucher", voucherRows)
                )
                : FinancialDataQualityCheck.warn(
                        "VOUCHER_ROWS_PRESENT",
                        "No voucher rows were found; analysis can only rely on account balances.",
                        Map.of("fa_voucher", voucherRows)
                ));

        checks.add(accountRows > 0 || !dataAvailable
                ? FinancialDataQualityCheck.ok(
                        "ACCOUNT_DIMENSION_AVAILABLE",
                        "Account master data coverage is sufficient for the available rows.",
                        Map.of("fa_account", accountRows)
                )
                : FinancialDataQualityCheck.warn(
                        "ACCOUNT_DIMENSION_AVAILABLE",
                        "Account master data was not found for the balance rows.",
                        Map.of("fa_account", accountRows)
                ));

        BigDecimal balanceDiff = decimal(metrics, "balanceCheckDiff");
        checks.add(balanceDiff.abs().compareTo(BALANCE_TOLERANCE) <= 0
                ? FinancialDataQualityCheck.ok(
                        "BALANCE_EQUATION",
                        "Asset = liability + equity within tolerance.",
                        Map.of("difference", balanceDiff)
                )
                : FinancialDataQualityCheck.warn(
                        "BALANCE_EQUATION",
                        "Asset, liability and equity do not reconcile within tolerance.",
                        Map.of("difference", balanceDiff)
                ));

        BigDecimal revenue = decimal(metrics, "revenue");
        BigDecimal expense = decimal(metrics, "expense");
        checks.add(revenue.compareTo(BigDecimal.ZERO) != 0 || expense.compareTo(BigDecimal.ZERO) != 0 || !dataAvailable
                ? FinancialDataQualityCheck.ok(
                        "PROFIT_METRICS_AVAILABLE",
                        "Profit and loss metrics are supported by current rows.",
                        Map.of("revenue", revenue, "expense", expense)
                )
                : FinancialDataQualityCheck.warn(
                        "PROFIT_METRICS_AVAILABLE",
                        "No income or expense activity was found; profit analysis is limited.",
                        Map.of("revenue", revenue, "expense", expense)
                ));

        return checks;
    }

    public String riskLevel(List<FinancialDataQualityCheck> checks) {
        if (checks.stream().anyMatch(check -> check.severity() == FinancialDataQualityCheck.Severity.BLOCKER)) {
            return "HIGH";
        }
        if (checks.stream().anyMatch(check -> check.severity() == FinancialDataQualityCheck.Severity.WARN)) {
            return "MEDIUM";
        }
        return "LOW";
    }

    public boolean needHumanReview(List<FinancialDataQualityCheck> checks) {
        return checks.stream().anyMatch(check -> check.severity() != FinancialDataQualityCheck.Severity.OK);
    }

    private BigDecimal decimal(Map<String, Object> metrics, String key) {
        if (metrics == null) {
            return BigDecimal.ZERO;
        }
        Object value = metrics.get(key);
        return value instanceof BigDecimal decimal ? decimal : BigDecimal.ZERO;
    }
}
