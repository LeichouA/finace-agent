package com.finance.agent.service.agent.tools;

import org.springframework.ai.tool.annotation.Tool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 查询工具集
 *
 * 提供给 QueryAgent 调用的工具方法
 */
@Slf4j
@Component
public class QueryTools {

    @Tool(description = "查询科目余额。返回指定科目的期初、本期发生、期末余额。参数：accountCode-科目编码，period-会计期间")
    public Map<String, Object> queryAccountBalance(String accountCode, String period) {
        log.info("[QueryTools] 查询科目余额: accountCode={}, period={}", accountCode, period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("accountCode", accountCode);
        result.put("accountName", getAccountName(accountCode));
        result.put("period", period);

        // 模拟数据
        Map<String, BigDecimal> balance = new LinkedHashMap<>();
        balance.put("期初余额", new BigDecimal("100000.00"));
        balance.put("本期借方发生", new BigDecimal("50000.00"));
        balance.put("本期贷方发生", new BigDecimal("30000.00"));
        balance.put("期末余额", new BigDecimal("120000.00"));

        result.put("balance", balance);
        result.put("balanceDirection", "借方");
        result.put("message", String.format("科目 %s(%s) 期末余额: %,.2f元",
            accountCode, getAccountName(accountCode), new BigDecimal("120000.00")));

        return result;
    }

    @Tool(description = "查询明细账。返回指定科目的明细发生情况。参数：accountCode-科目编码，period-会计期间，startDate-开始日期(可选)，endDate-结束日期(可选)")
    public Map<String, Object> queryDetailAccount(String accountCode, String period, String startDate, String endDate) {
        log.info("[QueryTools] 查询明细账: accountCode={}, period={}, startDate={}, endDate={}",
            accountCode, period, startDate, endDate);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("accountCode", accountCode);
        result.put("accountName", getAccountName(accountCode));
        result.put("period", period);

        // 模拟明细数据
        java.util.List<Map<String, Object>> details = new java.util.ArrayList<>();

        Map<String, Object> detail1 = new HashMap<>();
        detail1.put("date", "2026-03-05");
        detail1.put("voucherNo", "记-2026-03-001");
        detail1.put("summary", "收到销售货款");
        detail1.put("debit", new BigDecimal("50000.00"));
        detail1.put("credit", null);
        detail1.put("balance", new BigDecimal("150000.00"));
        details.add(detail1);

        Map<String, Object> detail2 = new HashMap<>();
        detail2.put("date", "2026-03-10");
        detail2.put("voucherNo", "记-2026-03-005");
        detail2.put("summary", "支付采购款");
        detail2.put("debit", null);
        detail2.put("credit", new BigDecimal("30000.00"));
        detail2.put("balance", new BigDecimal("120000.00"));
        details.add(detail2);

        result.put("details", details);
        result.put("totalCount", details.size());
        result.put("message", String.format("科目 %s 明细账查询完成，共 %d 条记录", getAccountName(accountCode), details.size()));

        return result;
    }

    @Tool(description = "查询总账。返回指定期间所有科目的汇总情况。参数：period-会计期间")
    public Map<String, Object> queryGeneralLedger(String period) {
        log.info("[QueryTools] 查询总账: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("queryTime", LocalDate.now().toString());

        // 模拟总账数据
        java.util.List<Map<String, Object>> ledger = new java.util.ArrayList<>();

        String[] accounts = {"1001", "1002", "1122", "1403", "1601", "2202", "4001", "6001"};
        for (String code : accounts) {
            Map<String, Object> account = new HashMap<>();
            account.put("accountCode", code);
            account.put("accountName", getAccountName(code));
            account.put("openingBalance", new BigDecimal(Math.random() * 100000).setScale(2, BigDecimal.ROUND_HALF_UP));
            account.put("periodDebit", new BigDecimal(Math.random() * 50000).setScale(2, BigDecimal.ROUND_HALF_UP));
            account.put("periodCredit", new BigDecimal(Math.random() * 50000).setScale(2, BigDecimal.ROUND_HALF_UP));
            account.put("closingBalance", new BigDecimal(Math.random() * 100000).setScale(2, BigDecimal.ROUND_HALF_UP));
            ledger.add(account);
        }

        result.put("ledger", ledger);
        result.put("totalAccounts", ledger.size());
        result.put("message", String.format("总账查询完成，共 %d 个科目", ledger.size()));

        return result;
    }

    @Tool(description = "查询试算平衡表。返回借贷平衡检查结果。参数：period-会计期间")
    public Map<String, Object> queryTrialBalance(String period) {
        log.info("[QueryTools] 查询试算平衡表: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("queryTime", LocalDate.now().toString());

        BigDecimal totalDebit = new BigDecimal("5680000.00");
        BigDecimal totalCredit = new BigDecimal("5680000.00");

        result.put("totalDebit", totalDebit);
        result.put("totalCredit", totalCredit);
        result.put("balanced", totalDebit.compareTo(totalCredit) == 0);
        result.put("difference", totalDebit.subtract(totalCredit));

        if (totalDebit.compareTo(totalCredit) == 0) {
            result.put("message", "试算平衡，借贷相等，金额为 " + String.format("%,.2f", totalDebit) + " 元");
        } else {
            result.put("message", "试算不平衡，差额 " + String.format("%,.2f", totalDebit.subtract(totalCredit).abs()) + " 元");
        }

        return result;
    }

    @Tool(description = "多维度分析。按指定维度分析财务数据。参数：dimension-维度(department部门/project项目/counterparty往来单位)，period-会计期间")
    public Map<String, Object> analyzeByDimension(String dimension, String period) {
        log.info("[QueryTools] 多维度分析: dimension={}, period={}", dimension, period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("dimension", dimension);
        result.put("period", period);

        // 模拟维度分析数据
        java.util.List<Map<String, Object>> analysis = new java.util.ArrayList<>();

        if ("department".equals(dimension)) {
            String[] departments = {"销售部", "采购部", "财务部", "行政部", "研发部"};
            for (String dept : departments) {
                Map<String, Object> item = new HashMap<>();
                item.put("name", dept);
                item.put("income", new BigDecimal(Math.random() * 1000000).setScale(2, BigDecimal.ROUND_HALF_UP));
                item.put("expense", new BigDecimal(Math.random() * 500000).setScale(2, BigDecimal.ROUND_HALF_UP));
                item.put("profit", new BigDecimal(Math.random() * 500000).setScale(2, BigDecimal.ROUND_HALF_UP));
                analysis.add(item);
            }
        } else if ("project".equals(dimension)) {
            String[] projects = {"项目A", "项目B", "项目C"};
            for (String project : projects) {
                Map<String, Object> item = new HashMap<>();
                item.put("name", project);
                item.put("income", new BigDecimal(Math.random() * 2000000).setScale(2, BigDecimal.ROUND_HALF_UP));
                item.put("cost", new BigDecimal(Math.random() * 1000000).setScale(2, BigDecimal.ROUND_HALF_UP));
                item.put("profit", new BigDecimal(Math.random() * 1000000).setScale(2, BigDecimal.ROUND_HALF_UP));
                analysis.add(item);
            }
        } else if ("counterparty".equals(dimension)) {
            String[] counterparties = {"供应商甲", "供应商乙", "客户A", "客户B"};
            for (String cp : counterparties) {
                Map<String, Object> item = new HashMap<>();
                item.put("name", cp);
                item.put("receivable", new BigDecimal(Math.random() * 500000).setScale(2, BigDecimal.ROUND_HALF_UP));
                item.put("payable", new BigDecimal(Math.random() * 300000).setScale(2, BigDecimal.ROUND_HALF_UP));
                analysis.add(item);
            }
        }

        result.put("analysis", analysis);
        result.put("message", String.format("按%s维度分析完成，共 %d 项数据", getDimensionName(dimension), analysis.size()));

        return result;
    }

    private String getAccountName(String accountCode) {
        Map<String, String> accountNames = new HashMap<>();
        accountNames.put("1001", "库存现金");
        accountNames.put("1002", "银行存款");
        accountNames.put("1012", "其他货币资金");
        accountNames.put("1122", "应收账款");
        accountNames.put("1123", "预付账款");
        accountNames.put("1403", "原材料");
        accountNames.put("1405", "库存商品");
        accountNames.put("1601", "固定资产");
        accountNames.put("2202", "应付账款");
        accountNames.put("2203", "预收账款");
        accountNames.put("4001", "实收资本");
        accountNames.put("6001", "主营业务收入");
        accountNames.put("6401", "主营业务成本");
        return accountNames.getOrDefault(accountCode, "未知科目-" + accountCode);
    }

    private String getDimensionName(String dimension) {
        switch (dimension) {
            case "department": return "部门";
            case "project": return "项目";
            case "counterparty": return "往来单位";
            default: return dimension;
        }
    }
}
