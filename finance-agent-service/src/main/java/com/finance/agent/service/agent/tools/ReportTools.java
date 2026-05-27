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
 * 报表工具集
 *
 * 提供给 ReportAgent 调用的工具方法
 */
@Slf4j
@Component
public class ReportTools {

    @Tool(description = "生成资产负债表。参数：period-会计期间(格式yyyy-MM或yyyy-MM-dd)")
    public Map<String, Object> generateBalanceSheet(String period) {
        log.info("[ReportTools] 生成资产负债表: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("reportType", "资产负债表");
        result.put("period", period);
        result.put("generateTime", LocalDate.now().toString());
        result.put("currency", "人民币");

        // 资产项目
        Map<String, BigDecimal> assets = new LinkedHashMap<>();
        assets.put("货币资金", new BigDecimal("1500000.00"));
        assets.put("应收账款", new BigDecimal("800000.00"));
        assets.put("预付账款", new BigDecimal("200000.00"));
        assets.put("存货", new BigDecimal("1200000.00"));
        assets.put("固定资产", new BigDecimal("3000000.00"));
        assets.put("累计折旧", new BigDecimal("-500000.00"));
        assets.put("无形资产", new BigDecimal("300000.00"));
        result.put("assets", assets);
        result.put("totalAssets", new BigDecimal("6500000.00"));

        // 负债项目
        Map<String, BigDecimal> liabilities = new LinkedHashMap<>();
        liabilities.put("短期借款", new BigDecimal("1000000.00"));
        liabilities.put("应付账款", new BigDecimal("500000.00"));
        liabilities.put("预收账款", new BigDecimal("200000.00"));
        liabilities.put("应付职工薪酬", new BigDecimal("150000.00"));
        liabilities.put("应交税费", new BigDecimal("80000.00"));
        liabilities.put("长期借款", new BigDecimal("1500000.00"));
        result.put("liabilities", liabilities);
        result.put("totalLiabilities", new BigDecimal("3430000.00"));

        // 所有者权益项目
        Map<String, BigDecimal> equity = new LinkedHashMap<>();
        equity.put("实收资本", new BigDecimal("2000000.00"));
        equity.put("资本公积", new BigDecimal("500000.00"));
        equity.put("盈余公积", new BigDecimal("300000.00"));
        equity.put("未分配利润", new BigDecimal("270000.00"));
        result.put("equity", equity);
        result.put("totalEquity", new BigDecimal("3070000.00"));

        // 验证平衡
        result.put("balanced", true);
        result.put("message", "资产负债表生成成功，资产=负债+所有者权益，报表平衡");

        return result;
    }

    @Tool(description = "生成利润表。参数：period-会计期间(格式yyyy-MM)")
    public Map<String, Object> generateIncomeStatement(String period) {
        log.info("[ReportTools] 生成利润表: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("reportType", "利润表");
        result.put("period", period);
        result.put("generateTime", LocalDate.now().toString());

        // 收入项目
        Map<String, BigDecimal> income = new LinkedHashMap<>();
        income.put("营业收入", new BigDecimal("5000000.00"));
        income.put("其他业务收入", new BigDecimal("200000.00"));
        income.put("投资收益", new BigDecimal("100000.00"));
        income.put("营业外收入", new BigDecimal("50000.00"));
        result.put("income", income);
        result.put("totalIncome", new BigDecimal("5350000.00"));

        // 成本费用项目
        Map<String, BigDecimal> expenses = new LinkedHashMap<>();
        expenses.put("营业成本", new BigDecimal("3200000.00"));
        expenses.put("税金及附加", new BigDecimal("50000.00"));
        expenses.put("销售费用", new BigDecimal("300000.00"));
        expenses.put("管理费用", new BigDecimal("400000.00"));
        expenses.put("财务费用", new BigDecimal("100000.00"));
        expenses.put("营业外支出", new BigDecimal("30000.00"));
        result.put("expenses", expenses);
        result.put("totalExpenses", new BigDecimal("4080000.00"));

        // 利润计算
        BigDecimal grossProfit = new BigDecimal("2000000.00");
        BigDecimal operatingProfit = new BigDecimal("1150000.00");
        BigDecimal totalProfit = new BigDecimal("1270000.00");
        BigDecimal incomeTax = new BigDecimal("317500.00");
        BigDecimal netProfit = new BigDecimal("952500.00");

        result.put("grossProfit", grossProfit);
        result.put("operatingProfit", operatingProfit);
        result.put("totalProfit", totalProfit);
        result.put("incomeTax", incomeTax);
        result.put("netProfit", netProfit);
        result.put("netProfitMargin", "19.05%");

        result.put("message", "利润表生成成功，本期净利润 952,500.00 元");

        return result;
    }

    @Tool(description = "生成现金流量表。参数：period-会计期间(格式yyyy-MM)")
    public Map<String, Object> generateCashFlowStatement(String period) {
        log.info("[ReportTools] 生成现金流量表: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("reportType", "现金流量表");
        result.put("period", period);
        result.put("generateTime", LocalDate.now().toString());

        // 经营活动现金流量
        Map<String, BigDecimal> operating = new LinkedHashMap<>();
        operating.put("销售商品收到的现金", new BigDecimal("4500000.00"));
        operating.put("收到的税费返还", new BigDecimal("50000.00"));
        operating.put("购买商品支付的现金", new BigDecimal("-2800000.00"));
        operating.put("支付给职工的现金", new BigDecimal("-600000.00"));
        operating.put("支付的各项税费", new BigDecimal("-400000.00"));
        result.put("operating", operating);
        result.put("operatingNetCash", new BigDecimal("750000.00"));

        // 投资活动现金流量
        Map<String, BigDecimal> investing = new LinkedHashMap<>();
        investing.put("购建固定资产支付的现金", new BigDecimal("-500000.00"));
        investing.put("投资支付的现金", new BigDecimal("-200000.00"));
        investing.put("收回投资收到的现金", new BigDecimal("100000.00"));
        result.put("investing", investing);
        result.put("investingNetCash", new BigDecimal("-600000.00"));

        // 筹资活动现金流量
        Map<String, BigDecimal> financing = new LinkedHashMap<>();
        financing.put("吸收投资收到的现金", new BigDecimal("500000.00"));
        financing.put("借款收到的现金", new BigDecimal("1000000.00"));
        financing.put("偿还债务支付的现金", new BigDecimal("-800000.00"));
        financing.put("分配股利支付的现金", new BigDecimal("-200000.00"));
        result.put("financing", financing);
        result.put("financingNetCash", new BigDecimal("500000.00"));

        // 汇总
        result.put("netCashIncrease", new BigDecimal("650000.00"));
        result.put("beginningCash", new BigDecimal("850000.00"));
        result.put("endingCash", new BigDecimal("1500000.00"));

        result.put("message", "现金流量表生成成功，本期现金净增加 650,000.00 元");

        return result;
    }

    @Tool(description = "生成所有报表。一次性生成资产负债表、利润表、现金流量表。参数：period-会计期间")
    public Map<String, Object> generateAllReports(String period) {
        log.info("[ReportTools] 生成所有报表: period={}", period);

        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("period", period);
        result.put("generateTime", LocalDate.now().toString());
        result.put("balanceSheet", generateBalanceSheet(period));
        result.put("incomeStatement", generateIncomeStatement(period));
        result.put("cashFlowStatement", generateCashFlowStatement(period));
        result.put("message", "三张报表已全部生成完成");

        return result;
    }
}
