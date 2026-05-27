package com.finance.agent.core.skill.impl;

import com.finance.agent.core.skill.*;
import com.finance.agent.core.skill.model.SkillContext;
import com.finance.agent.core.skill.model.SkillResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 科目余额查询技能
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
        return """
            查询指定科目的余额信息，包括期初余额、本期发生额、期末余额。
            支持按会计期间查询，支持多科目批量查询。
            """;
    }

    @Override
    public SkillCategory getCategory() {
        return SkillCategory.QUERY;
    }

    @Override
    public List<SkillParam> getInputParams() {
        return Arrays.asList(
            SkillParam.withEnum("accountCode", "科目编码或名称", Arrays.asList(
                "1001", "1002", "1122", "2202", "4001", "6001",
                "库存现金", "银行存款", "应收账款", "应付账款", "实收资本", "主营业务收入"
            )),
            SkillParam.optional("period", "string", "会计期间，格式yyyy-MM"),
            SkillParam.optional("includeDetail", "boolean", "是否包含明细账，默认false")
        );
    }

    @Override
    public SkillOutput getOutput() {
        return SkillOutput.withSchema("科目余额信息", """
            {
              "type": "object",
              "properties": {
                "accountCode": {"type": "string"},
                "accountName": {"type": "string"},
                "period": {"type": "string"},
                "openingBalance": {"type": "number"},
                "periodDebit": {"type": "number"},
                "periodCredit": {"type": "number"},
                "closingBalance": {"type": "number"},
                "balanceDirection": {"type": "string", "enum": ["借", "贷"]}
              }
            }
            """);
    }

    @Override
    public String getPrecondition() {
        return "科目编码或名称有效，会计期间未结账";
    }

    @Override
    public String getPostcondition() {
        return "返回准确的科目余额数据";
    }

    @Override
    public List<SkillExample> getExamples() {
        return Arrays.asList(
            SkillExample.of(
                "查询银行存款余额",
                Map.of("accountCode", "1002", "period", "2024-03"),
                Map.of("accountCode", "1002", "accountName", "银行存款", "closingBalance", 1250000.00)
            ),
            SkillExample.of(
                "查一下应收账款还有多少钱",
                Map.of("accountCode", "应收账款"),
                Map.of("accountCode", "1122", "accountName", "应收账款", "closingBalance", 580000.00)
            )
        );
    }

    @Override
    public SkillResult execute(SkillContext context) {
        log.info("[AccountBalanceQuerySkill] 执行科目余额查询");

        String accountCode = context.getParamAsString("accountCode");
        String period = context.getParamAsString("period");

        if (accountCode == null || accountCode.isEmpty()) {
            return SkillResult.needClarification(
                Arrays.asList("请指定要查询的科目", "例如：银行存款、应收账款、1002")
            );
        }

        // TODO: 调用实际的查询服务
        // 这里返回模拟数据
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("accountCode", normalizeAccountCode(accountCode));
        result.put("accountName", getAccountName(accountCode));
        result.put("period", period != null ? period : "2024-03");
        result.put("openingBalance", 1000000.00);
        result.put("periodDebit", 500000.00);
        result.put("periodCredit", 250000.00);
        result.put("closingBalance", 1250000.00);
        result.put("balanceDirection", "借");

        return SkillResult.success(result);
    }

    private String normalizeAccountCode(String code) {
        Map<String, String> nameToCode = new HashMap<>();
        nameToCode.put("库存现金", "1001");
        nameToCode.put("银行存款", "1002");
        nameToCode.put("应收账款", "1122");
        nameToCode.put("应付账款", "2202");
        nameToCode.put("实收资本", "4001");
        nameToCode.put("主营业务收入", "6001");

        return nameToCode.getOrDefault(code, code);
    }

    private String getAccountName(String code) {
        Map<String, String> codeToName = new HashMap<>();
        codeToName.put("1001", "库存现金");
        codeToName.put("1002", "银行存款");
        codeToName.put("1122", "应收账款");
        codeToName.put("2202", "应付账款");
        codeToName.put("4001", "实收资本");
        codeToName.put("6001", "主营业务收入");

        return codeToName.getOrDefault(code, code);
    }
}
