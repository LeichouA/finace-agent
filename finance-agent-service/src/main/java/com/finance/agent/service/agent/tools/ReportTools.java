package com.finance.agent.service.agent.tools;

import com.finance.agent.service.agent.grounding.FinancialReportDataGroundingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Report tools backed by database queries.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportTools {

    private final FinancialReportDataGroundingService financialReportDataGroundingService;

    @Tool(description = """
            Analyze financial report data from the database.
            Parameters: period - accounting period in yyyy-MM, for example 2026-02.
            Mandatory rule: use this tool before answering any financial report data analysis request.
            If the tool returns dataAvailable=false, say there is no data and do not invent numbers.
            """)
    public Map<String, Object> analyzeFinancialReport(String period) {
        log.info("[ReportTools] analyzeFinancialReport: period={}", period);
        return safeReportResult(period, "financial_report_analysis");
    }

    @Tool(description = """
            Generate a balance sheet from database-backed account balance data.
            Parameters: period - accounting period in yyyy-MM.
            If no database rows exist for the period, return no data instead of sample values.
            """)
    public Map<String, Object> generateBalanceSheet(String period) {
        log.info("[ReportTools] generateBalanceSheet: period={}", period);
        return safeReportResult(period, "balance_sheet");
    }

    @Tool(description = """
            Generate an income statement from database-backed account balance data.
            Parameters: period - accounting period in yyyy-MM.
            If no database rows exist for the period, return no data instead of sample values.
            """)
    public Map<String, Object> generateIncomeStatement(String period) {
        log.info("[ReportTools] generateIncomeStatement: period={}", period);
        return safeReportResult(period, "income_statement");
    }

    @Tool(description = """
            Generate a cash flow statement only when database evidence supports it.
            Parameters: period - accounting period in yyyy-MM.
            Current datasource does not contain direct cash-flow rows, so never estimate cash-flow figures.
            """)
    public Map<String, Object> generateCashFlowStatement(String period) {
        log.info("[ReportTools] generateCashFlowStatement: period={}", period);
        Map<String, Object> result = safeReportResult(period, "cash_flow_statement");
        result.put("cashFlowSupported", false);
        result.put("cashFlowMessage", "Current database grounding uses account balances and voucher counts only; cash-flow figures are not estimated.");
        return result;
    }

    @Tool(description = """
            Generate all financial reports from database-backed financial data.
            Parameters: period - accounting period in yyyy-MM.
            If no database rows exist for the period, return no data instead of sample values.
            """)
    public Map<String, Object> generateAllReports(String period) {
        log.info("[ReportTools] generateAllReports: period={}", period);
        return safeReportResult(period, "all_reports");
    }

    private Map<String, Object> reportResult(String period, String requestedReportType) {
        Map<String, Object> result = new LinkedHashMap<>(
                financialReportDataGroundingService.analyzePeriod(period).toToolResult()
        );
        result.put("requestedReportType", requestedReportType);
        result.put("mockData", false);
        return result;
    }

    private Map<String, Object> safeReportResult(String period, String requestedReportType) {
        try {
            return reportResult(period, requestedReportType);
        } catch (Exception e) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("success", false);
            result.put("grounded", true);
            result.put("dataAvailable", false);
            result.put("requestedReportType", requestedReportType);
            result.put("mockData", false);
            result.put("message", "Financial report data could not be queried; do not generate analysis.");
            result.put("error", e.getMessage() == null ? "unknown error" : e.getMessage());
            return result;
        }
    }
}
