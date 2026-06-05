package com.finance.agent.core.skill.impl;

import com.finance.agent.core.skill.Skill;
import com.finance.agent.core.skill.SkillExample;
import com.finance.agent.core.skill.SkillOutput;
import com.finance.agent.core.skill.SkillParam;
import com.finance.agent.core.skill.model.SkillContext;
import com.finance.agent.core.skill.model.SkillResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Financial report skill metadata.
 *
 * Runtime report generation must be handled by a database-grounded service.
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
        return "生成或分析财务报表，但必须先通过数据库取数服务获取真实数据；没有数据时不能生成示例报表。";
    }

    @Override
    public SkillCategory getCategory() {
        return SkillCategory.REPORT;
    }

    @Override
    public List<SkillParam> getInputParams() {
        return List.of(
                SkillParam.withEnum("reportType", "报表类型", List.of(
                        "balance_sheet", "income_statement", "cash_flow", "all_reports"
                )),
                SkillParam.required("period", "string", "会计期间，格式 yyyy-MM")
        );
    }

    @Override
    public SkillOutput getOutput() {
        return SkillOutput.of("object", "数据库取数后的财务报表分析结果，或无数据说明");
    }

    @Override
    public String getPrecondition() {
        return "必须能够访问财务数据库，并且目标期间存在科目余额、凭证或报表基础数据。";
    }

    @Override
    public String getPostcondition() {
        return "所有输出金额都有数据库证据；无数据时返回明确的无数据结果。";
    }

    @Override
    public List<SkillExample> getExamples() {
        return List.of(
                SkillExample.withExplanation(
                        "分析2026年2月财报数据",
                        Map.of("reportType", "all_reports", "period", "2026-02"),
                        Map.of("dataAvailable", false, "message", "数据库未查询到 2026-02 的财报基础数据"),
                        "无数据库数据时，必须拒绝生成金额和趋势。"
                )
        );
    }

    @Override
    public SkillResult execute(SkillContext context) {
        String reportType = context.getParamAsString("reportType");
        String period = context.getParamAsString("period");
        log.warn("[FinancialReportSkill] Refused non-grounded report generation. reportType={}, period={}",
                reportType, period);
        return SkillResult.failure(
                "REPORT_DATA_NOT_GROUNDED",
                "Financial report generation requires database grounding. Use ReportTools/FinancialReportDataGroundingService and do not generate mock report data."
        );
    }
}
