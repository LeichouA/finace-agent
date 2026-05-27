package com.finance.agent.service.agent;

import com.finance.agent.service.voucher.VoucherGeneratorService;
import com.finance.agent.service.voucher.model.VoucherPreview;
import org.springframework.ai.tool.annotation.Tool;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 财务工具集
 * 
 * 提供给LLM调用的工具方法，使用@Tool注解标记
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FinanceTools {
    
    private final VoucherGeneratorService voucherGeneratorService;
    
    /**
     * 智能生成凭证
     */
    @Tool(description = "生成会计凭证。根据业务描述自动生成借贷分录。参数：description-业务描述，period-会计期间(格式yyyy-MM)")
    public Map<String, Object> generateVoucher(String description, String period) {
        log.info("工具调用: generateVoucher, description={}, period={}", description, period);
        
        try {
            VoucherPreview preview = voucherGeneratorService.generatePreview(description, period);
            
            Map<String, Object> result = new HashMap<>();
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
            
            return result;
        } catch (Exception e) {
            log.error("生成凭证失败", e);
            Map<String, Object> result = new HashMap<>();
            result.put("success", false);
            result.put("error", e.getMessage());
            return result;
        }
    }
    
    /**
     * 查询科目余额
     */
    @Tool(description = "查询科目余额。返回指定科目的期初、本期发生、期末余额。参数：accountCode-科目编码，period-会计期间")
    public Map<String, Object> queryAccountBalance(String accountCode, String period) {
        log.info("工具调用: queryAccountBalance, accountCode={}, period={}", accountCode, period);
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("accountCode", accountCode);
        result.put("accountName", getAccountName(accountCode));
        result.put("period", period);
        result.put("openingBalance", new BigDecimal("100000.00"));
        result.put("periodDebit", new BigDecimal("50000.00"));
        result.put("periodCredit", new BigDecimal("30000.00"));
        result.put("closingBalance", new BigDecimal("120000.00"));
        result.put("balanceDirection", "debit");
        
        return result;
    }
    
    /**
     * 生成财务报表
     */
    @Tool(description = "生成财务报表。支持资产负债表、利润表、现金流量表。参数：reportType-报表类型(balance_sheet/income_statement/cash_flow)，period-会计期间")
    public Map<String, Object> generateReport(String reportType, String period) {
        log.info("工具调用: generateReport, reportType={}, period={}", reportType, period);
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("reportType", reportType);
        result.put("period", period);
        result.put("generateTime", LocalDate.now().toString());
        
        switch (reportType) {
            case "balance_sheet":
                result.put("reportName", "资产负债表");
                result.put("data", generateBalanceSheetData());
                break;
            case "income_statement":
                result.put("reportName", "利润表");
                result.put("data", generateIncomeStatementData());
                break;
            case "cash_flow":
                result.put("reportName", "现金流量表");
                result.put("data", generateCashFlowData());
                break;
            default:
                result.put("success", false);
                result.put("error", "不支持的报表类型: " + reportType);
        }
        
        return result;
    }
    
    /**
     * 计算税费
     */
    @Tool(description = "计算税费。根据收入和成本计算应交税费。参数：income-收入金额，cost-成本金额，taxType-税种(vat/income_tax)")
    public Map<String, Object> calculateTax(BigDecimal income, BigDecimal cost, String taxType) {
        log.info("工具调用: calculateTax, income={}, cost={}, taxType={}", income, cost, taxType);
        
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("income", income);
        result.put("cost", cost);
        result.put("taxType", taxType);
        
        if ("vat".equals(taxType)) {
            BigDecimal vatRate = new BigDecimal("0.13");
            BigDecimal outputTax = income.multiply(vatRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal inputTax = cost.multiply(vatRate).setScale(2, RoundingMode.HALF_UP);
            BigDecimal payableVat = outputTax.subtract(inputTax).setScale(2, RoundingMode.HALF_UP);
            
            result.put("outputTax", outputTax);
            result.put("inputTax", inputTax);
            result.put("payableVat", payableVat);
            result.put("message", String.format("销项税额: %s元，进项税额: %s元，应交增值税: %s元",
                    outputTax, inputTax, payableVat.compareTo(BigDecimal.ZERO) > 0 ? payableVat : "0（留抵" + payableVat.abs() + "元）"));
        } else if ("income_tax".equals(taxType)) {
            BigDecimal profit = income.subtract(cost);
            BigDecimal incomeTax = profit.multiply(new BigDecimal("0.25")).setScale(2, RoundingMode.HALF_UP);
            
            result.put("profit", profit);
            result.put("incomeTax", incomeTax);
            result.put("message", String.format("利润总额: %s元，应交企业所得税(25%%): %s元", profit, incomeTax));
        }
        
        return result;
    }
    
    /**
     * 获取当前日期
     */
    @Tool(description = "获取当前日期和会计期间")
    public Map<String, Object> getCurrentDate() {
        LocalDate today = LocalDate.now();
        Map<String, Object> result = new HashMap<>();
        result.put("date", today.toString());
        result.put("period", today.format(DateTimeFormatter.ofPattern("yyyy-MM")));
        result.put("year", today.getYear());
        result.put("month", today.getMonthValue());
        return result;
    }
    
    private String getAccountName(String accountCode) {
        Map<String, String> accountNames = new HashMap<>();
        accountNames.put("1001", "库存现金");
        accountNames.put("1002", "银行存款");
        accountNames.put("1122", "应收账款");
        accountNames.put("2202", "应付账款");
        accountNames.put("4001", "实收资本");
        accountNames.put("6001", "主营业务收入");
        return accountNames.getOrDefault(accountCode, "未知科目");
    }
    
    private Map<String, Object> generateBalanceSheetData() {
        Map<String, Object> data = new HashMap<>();
        Map<String, BigDecimal> assets = new HashMap<>();
        assets.put("货币资金", new BigDecimal("1000000.00"));
        assets.put("应收账款", new BigDecimal("500000.00"));
        assets.put("存货", new BigDecimal("300000.00"));
        assets.put("固定资产", new BigDecimal("2000000.00"));
        data.put("assets", assets);
        data.put("totalAssets", new BigDecimal("3800000.00"));
        
        Map<String, BigDecimal> liabilities = new HashMap<>();
        liabilities.put("应付账款", new BigDecimal("200000.00"));
        liabilities.put("短期借款", new BigDecimal("500000.00"));
        data.put("liabilities", liabilities);
        data.put("totalLiabilities", new BigDecimal("700000.00"));
        
        Map<String, BigDecimal> equity = new HashMap<>();
        equity.put("实收资本", new BigDecimal("2000000.00"));
        equity.put("未分配利润", new BigDecimal("1100000.00"));
        data.put("equity", equity);
        data.put("totalEquity", new BigDecimal("3100000.00"));
        
        return data;
    }
    
    private Map<String, Object> generateIncomeStatementData() {
        Map<String, Object> data = new HashMap<>();
        data.put("operatingIncome", new BigDecimal("5000000.00"));
        data.put("operatingCost", new BigDecimal("3500000.00"));
        data.put("grossProfit", new BigDecimal("1500000.00"));
        data.put("operatingExpenses", new BigDecimal("300000.00"));
        data.put("netProfit", new BigDecimal("900000.00"));
        return data;
    }
    
    private Map<String, Object> generateCashFlowData() {
        Map<String, Object> data = new HashMap<>();
        data.put("operatingCashFlow", new BigDecimal("800000.00"));
        data.put("investingCashFlow", new BigDecimal("-200000.00"));
        data.put("financingCashFlow", new BigDecimal("300000.00"));
        data.put("netCashFlow", new BigDecimal("900000.00"));
        return data;
    }
}
