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
 * Account balance query skill metadata.
 *
 * Runtime balance queries must be handled by database-backed QueryTools.
 */
@Slf4j
@Component
public class AccountBalanceQuerySkill implements Skill {

    @Override
    public String getSkillId() {
        return "account_balance_query";
    }

    @Override
    public String getName() {
        return "科目余额查询";
    }

    @Override
    public String getDescription() {
        return "查询指定科目的数据库余额；没有数据库结果时不能生成示例余额。";
    }

    @Override
    public SkillCategory getCategory() {
        return SkillCategory.QUERY;
    }

    @Override
    public List<SkillParam> getInputParams() {
        return List.of(
                SkillParam.required("accountCode", "string", "科目编码"),
                SkillParam.required("period", "string", "会计期间，格式 yyyy-MM")
        );
    }

    @Override
    public SkillOutput getOutput() {
        return SkillOutput.of("object", "数据库科目余额查询结果，或无数据说明");
    }

    @Override
    public String getPrecondition() {
        return "必须能够访问 fa_account_balance，并且提供 accountCode 和 period。";
    }

    @Override
    public String getPostcondition() {
        return "所有余额字段都来自数据库；无数据时返回明确的无数据结果。";
    }

    @Override
    public List<SkillExample> getExamples() {
        return List.of(
                SkillExample.withExplanation(
                        "查询1002科目2026-02余额",
                        Map.of("accountCode", "1002", "period", "2026-02"),
                        Map.of("dataAvailable", false, "message", "数据库未查询到该科目余额"),
                        "无数据库结果时，必须返回无数据，不能生成余额金额。"
                )
        );
    }

    @Override
    public SkillResult execute(SkillContext context) {
        String accountCode = context.getParamAsString("accountCode");
        String period = context.getParamAsString("period");
        log.warn("[AccountBalanceQuerySkill] Refused non-grounded balance query. accountCode={}, period={}",
                accountCode, period);
        return SkillResult.failure(
                "ACCOUNT_BALANCE_NOT_GROUNDED",
                "Account balance query requires database grounding. Use QueryTools.queryAccountBalance and do not generate mock balance data."
        );
    }
}
