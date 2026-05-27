package com.finance.agent.core.skill.impl;

import com.finance.agent.core.skill.*;
import com.finance.agent.core.skill.model.SkillContext;
import com.finance.agent.core.skill.model.SkillResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 财务报表生成技能
 */
@Slf4j
@Component
public class FinancialReportSkill implements Skill {

    @Override
    public String getSkillId() {
        return "financial_report";
    }

    @Override
    public String getName() {
        return "财务报表生成";
    }

    @Override
    public String getDescription() {
        return """
            生成标准财务报表，包括资产负债表、利润表、现金流量表。
            自动汇总账务数据，确保报表平衡。
            """;
    }

    @Override
    public SkillCategory getCategory() {
        return SkillCategory.REPORT;
    }

    @Override
    public List<SkillParam> getInputParams() {
        return Arrays.asList(
            SkillParam.withEnum("reportType", "报表类型", Arrays.asList(
                "balance_sheet", "income_statement", "cash_flow"
            )),
            SkillParam.required("period", "string", "会计期间，格式yyyy-MM"),
            SkillParam.optional("format", "string", "输出格式：json/excel/pdf，默认json")
        );
    }

    @Override
    public SkillOutput getOutput() {
        return SkillOutput.of("object", "完整的财务报表数据");
    }

    @Override
    public String getPrecondition() {
        return "会计期间已结账，账务数据完整";
    }

    @Override
    public String getPostcondition() {
        return "报表数据准确，资产=负债+所有者权益";
    }

    @Override
    public List<SkillExample> getExamples() {
        return Arrays.asList(
            SkillExample.of(
                "生成2024年3月的资产负债表",
                Map.of("reportType", "balance_sheet", "period", "2024-03"),
                Map.of("reportType", "资产负债表", "totalAssets", 5000000.00, "totalLiabilities", 2000000.00, "totalEquity", 3000000.00)
            ),
            SkillExample.of(
                "帮我出一份利润表",
                Map.of("reportType", "income_statement", "period", "2024-03"),
                Map.of("reportType", "利润表", "operatingIncome", 10000000.00, "netProfit", 1500000.00)
            )
        );
    }

    @Override
    public SkillResult execute(SkillContext context) {
        log.info("[FinancialReportSkill] 执行报表生成");

        String reportType = context.getParamAsString("reportType");
        String period = context.getParamAsString("period");

        if (reportType == null) {
            return SkillResult.needClarification(
                Arrays.asList("请指定要生成的报表类型", "可选：资产负债表、利润表、现金流量表")
            );
        }

        // TODO: 调用实际的报表生成服务
        Map<String, Object> result = generateMockReport(reportType, period);
        return SkillResult.success(result);
    }

    private Map<String, Object> generateMockReport(String reportType, String period) {
        Map<String, Object> report = new LinkedHashMap<>();
        report.put("period", period);
        report.put("generateTime", new Date().toString());

        switch (reportType) {
            case "balance_sheet":
                report.put("reportName", "资产负债表");
                report.put("totalAssets", 5000000.00);
                report.put("totalLiabilities", 2000000.00);
                report.put("totalEquity", 3000000.00);
                report.put("balanced", true);
                break;
            case "income_statement":
                report.put("reportName", "利润表");
                report.put("operatingIncome", 10000000.00);
                report.put("operatingCost", 7000000.00);
                report.put("grossProfit", 3000000.00);
                report.put("netProfit", 1500000.00);
                break;
            case "cash_flow":
                report.put("reportName", "现金流量表");
                report.put("operatingCashFlow", 800000.00);
                report.put("investingCashFlow", -200000.00);
                report.put("financingCashFlow", 300000.00);
                report.put("netCashFlow", 900000.00);
                break;
        }

        return report;
    }
}
