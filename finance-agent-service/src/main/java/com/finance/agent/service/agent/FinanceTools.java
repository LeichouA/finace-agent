package com.finance.agent.service.agent;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finance.agent.service.agent.grounding.FinancialReportDataGroundingService;
import com.finance.agent.service.entity.Account;
import com.finance.agent.service.entity.AccountBalance;
import com.finance.agent.service.mapper.AccountBalanceMapper;
import com.finance.agent.service.mapper.AccountMapper;
import com.finance.agent.service.voucher.VoucherGeneratorService;
import com.finance.agent.service.voucher.model.VoucherPreview;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * General finance tools.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FinanceTools {

    private final VoucherGeneratorService voucherGeneratorService;
    private final FinancialReportDataGroundingService financialReportDataGroundingService;
    private final AccountBalanceMapper accountBalanceMapper;
    private final AccountMapper accountMapper;

    @Tool(description = "Generate an accounting voucher preview from a business description. Parameters: description, period.")
    public Map<String, Object> generateVoucher(String description, String period) {
        log.info("[FinanceTools] generateVoucher, description={}, period={}", description, period);

        try {
            VoucherPreview preview = voucherGeneratorService.generatePreview(description, period);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", true);
            result.put("voucherNo", preview.getVoucherNo());
            result.put("voucherDate", preview.getVoucherDate());
            result.put("period", preview.getPeriod());
            result.put("matchedTemplate", preview.getMatchedTemplate());
            result.put("confidence", preview.getConfidence());
            result.put("debitTotal", preview.getDebitTotal());
            result.put("creditTotal", preview.getCreditTotal());
            result.put("entries", preview.getEntries());
            result.put("suggestions", preview.getSuggestions());
            result.put("message", "Voucher preview generated. It has not been saved to database.");
            return result;
        } catch (Exception e) {
            log.error("[FinanceTools] generateVoucher failed", e);
            return error("Voucher preview generation failed: " + e.getMessage());
        }
    }

    @Tool(description = """
            Query account balance from database.
            Parameters: accountCode - account code, period - accounting period in yyyy-MM.
            If no database row exists, return dataAvailable=false and do not invent balance values.
            """)
    public Map<String, Object> queryAccountBalance(String accountCode, String period) {
        log.info("[FinanceTools] queryAccountBalance, accountCode={}, period={}", accountCode, period);

        if (accountCode == null || accountCode.isBlank() || period == null || period.isBlank()) {
            return noData("accountCode and period are required.");
        }

        AccountBalance balance = accountBalanceMapper.selectOne(
                Wrappers.<AccountBalance>lambdaQuery()
                        .eq(AccountBalance::getAccountCode, accountCode)
                        .eq(AccountBalance::getPeriod, period)
                        .last("LIMIT 1")
        );
        if (balance == null) {
            Map<String, Object> result = noData("No account balance row found for accountCode=" + accountCode + ", period=" + period);
            result.put("accountCode", accountCode);
            result.put("period", period);
            result.put("sourceTable", "fa_account_balance");
            return result;
        }

        Account account = accountMapper.selectOne(
                Wrappers.<Account>lambdaQuery().eq(Account::getCode, accountCode).last("LIMIT 1")
        );

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("grounded", true);
        result.put("dataAvailable", true);
        result.put("sourceTable", "fa_account_balance");
        result.put("accountCode", accountCode);
        result.put("accountName", account == null ? "" : account.getName());
        result.put("period", period);
        result.put("openingBalance", balance.getOpeningBalance());
        result.put("periodDebit", balance.getPeriodDebit());
        result.put("periodCredit", balance.getPeriodCredit());
        result.put("closingBalance", balance.getClosingBalance());
        result.put("evidence", Map.of(
                "source", "database:fa_account_balance",
                "filters", Map.of("accountCode", accountCode, "period", period),
                "rowCount", 1
        ));
        return result;
    }

    @Tool(description = """
            Generate financial report data from database.
            Parameters: reportType - balance_sheet/income_statement/cash_flow/all_reports, period - yyyy-MM.
            Never return sample values. If no database rows exist, return dataAvailable=false.
            """)
    public Map<String, Object> generateReport(String reportType, String period) {
        log.info("[FinanceTools] generateReport, reportType={}, period={}", reportType, period);

        try {
            Map<String, Object> result = new LinkedHashMap<>(
                    financialReportDataGroundingService.analyzePeriod(period).toToolResult()
            );
            result.put("reportType", reportType);
            result.put("mockData", false);
            if ("cash_flow".equals(reportType) || "cash_flow_statement".equals(reportType)) {
                result.put("cashFlowSupported", false);
                result.put("cashFlowMessage", "Current database grounding does not contain direct cash-flow rows; cash-flow values are not estimated.");
            }
            return result;
        } catch (Exception e) {
            log.error("[FinanceTools] generateReport failed", e);
            Map<String, Object> result = noData("Financial report data could not be queried; do not generate analysis.");
            result.put("reportType", reportType);
            result.put("period", period);
            result.put("mockData", false);
            result.put("error", e.getMessage() == null ? "unknown error" : e.getMessage());
            return result;
        }
    }

    @Tool(description = "Calculate tax from user-provided income and cost. Parameters: income, cost, taxType(vat/income_tax).")
    public Map<String, Object> calculateTax(BigDecimal income, BigDecimal cost, String taxType) {
        log.info("[FinanceTools] calculateTax, income={}, cost={}, taxType={}", income, cost, taxType);

        BigDecimal safeIncome = income == null ? BigDecimal.ZERO : income;
        BigDecimal safeCost = cost == null ? BigDecimal.ZERO : cost;
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", true);
        result.put("income", safeIncome);
        result.put("cost", safeCost);
        result.put("taxType", taxType);

        if ("vat".equals(taxType)) {
            BigDecimal vatRate = new BigDecimal("0.13");
            BigDecimal outputTax = safeIncome.multiply(vatRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal inputTax = safeCost.multiply(vatRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal payableVat = outputTax.subtract(inputTax).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            result.put("outputTax", outputTax);
            result.put("inputTax", inputTax);
            result.put("payableVat", payableVat);
        } else if ("income_tax".equals(taxType)) {
            BigDecimal profit = safeIncome.subtract(safeCost);
            BigDecimal incomeTax = profit.max(BigDecimal.ZERO)
                    .multiply(new BigDecimal("0.25"))
                    .setScale(2, RoundingMode.HALF_UP);
            result.put("profit", profit);
            result.put("incomeTax", incomeTax);
        } else {
            result.put("success", false);
            result.put("message", "Unsupported taxType: " + taxType);
        }

        return result;
    }

    @Tool(description = "Get current date and accounting period.")
    public Map<String, Object> getCurrentDate() {
        LocalDate today = LocalDate.now();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("date", today.toString());
        result.put("period", today.format(DateTimeFormatter.ofPattern("yyyy-MM")));
        result.put("year", today.getYear());
        result.put("month", today.getMonthValue());
        return result;
    }

    private Map<String, Object> noData(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", false);
        result.put("grounded", true);
        result.put("dataAvailable", false);
        result.put("message", message);
        return result;
    }

    private Map<String, Object> error(String message) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("success", false);
        result.put("message", message);
        return result;
    }
}
