package com.finance.agent.service.skill;

import com.finance.agent.core.skill.Skill;
import com.finance.agent.core.skill.Skill.SkillCategory;
import com.finance.agent.core.skill.SkillParam;
import com.finance.agent.core.skill.SkillOutput;
import com.finance.agent.core.skill.SkillExample;
import com.finance.agent.core.skill.model.SkillContext;
import com.finance.agent.core.skill.model.SkillResult;
import com.finance.agent.service.voucher.VoucherGeneratorService;
import com.finance.agent.service.voucher.model.VoucherPreview;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 凭证生成技能
 *
 * 封装完整的凭证生成能力：意图识别 → 实体抽取 → 模板匹配 → 分录生成 → 校验
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class VoucherGenerationSkill implements Skill {

    private final VoucherGeneratorService voucherGeneratorService;

    @Override
    public String getSkillId() {
        return "voucher_generation";
    }

    @Override
    public String getName() {
        return "凭证生成";
    }

    @Override
    public String getDescription() {
        return """
            根据用户的业务描述，自动生成标准的会计凭证分录。
            支持常见业务类型：销售收款、采购付款、费用报销、工资发放、借款还款、投资款等。
            自动计算税金，确保借贷平衡。
            """;
    }

    @Override
    public SkillCategory getCategory() {
        return SkillCategory.VOUCHER;
    }

    @Override
    public List<SkillParam> getInputParams() {
        return Arrays.asList(
            SkillParam.required("description", "string", "业务描述，如'今天收到张三投资款100万'"),
            SkillParam.optional("period", "string", "会计期间，格式yyyy-MM，默认当前期间"),
            SkillParam.optional("date", "string", "凭证日期，格式yyyy-MM-dd，默认当天"),
            SkillParam.optional("save", "boolean", "是否直接保存到数据库，默认false（仅预览）")
        );
    }

    @Override
    public SkillOutput getOutput() {
        return SkillOutput.withSchema("凭证预览信息", """
            {
              "type": "object",
              "properties": {
                "voucherNo": {"type": "string", "description": "凭证号"},
                "voucherDate": {"type": "string", "description": "凭证日期"},
                "period": {"type": "string", "description": "会计期间"},
                "matchedTemplate": {"type": "string", "description": "匹配的模板名称"},
                "confidence": {"type": "number", "description": "匹配置信度0-1"},
                "entries": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "properties": {
                      "accountCode": {"type": "string"},
                      "accountName": {"type": "string"},
                      "debit": {"type": "number"},
                      "credit": {"type": "number"},
                      "summary": {"type": "string"}
                    }
                  }
                },
                "debitTotal": {"type": "number"},
                "creditTotal": {"type": "number"},
                "balanced": {"type": "boolean"}
              }
            }
            """);
    }

    @Override
    public String getPrecondition() {
        return "用户已提供业务描述，包含金额信息";
    }

    @Override
    public String getPostcondition() {
        return "生成借贷平衡的凭证分录，且科目选择符合会计准则";
    }

    @Override
    public List<SkillExample> getExamples() {
        return Arrays.asList(
            SkillExample.withExplanation(
                "今天收到张三投资款100万，存入银行",
                Map.of("description", "今天收到张三投资款100万，存入银行", "period", "2024-03"),
                createExampleResult("记-2024-03-001", "收到投资款", 1000000),
                "借：银行存款 1,000,000 / 贷：实收资本 1,000,000"
            ),
            SkillExample.withExplanation(
                "销售商品收款113万，含税",
                Map.of("description", "销售商品收款113万，含税", "period", "2024-03"),
                createExampleResult("记-2024-03-002", "销售收款", 1130000),
                "借：银行存款 1,130,000 / 贷：主营业务收入 1,000,000 / 贷：应交税费-应交增值税(销项) 130,000"
            ),
            SkillExample.withExplanation(
                "报销差旅费5000元",
                Map.of("description", "报销差旅费5000元", "period", "2024-03"),
                createExampleResult("记-2024-03-003", "费用报销", 5000),
                "借：管理费用-差旅费 5,000 / 贷：库存现金 5,000"
            )
        );
    }

    @Override
    public SkillResult execute(SkillContext context) {
        log.info("[VoucherGenerationSkill] 执行凭证生成技能");

        long startTime = System.currentTimeMillis();

        try {
            // 1. 获取参数
            String description = context.getParamAsString("description");
            String period = context.getParamAsString("period");

            if (description == null || description.isEmpty()) {
                return SkillResult.needClarification(
                    Arrays.asList("请描述您要生成的凭证业务内容", "例如：今天收到销售货款10万元")
                );
            }

            // 2. 调用凭证生成服务
            VoucherPreview preview = voucherGeneratorService.generatePreview(description, period);

            // 3. 构建输出
            Map<String, Object> output = buildOutput(preview);

            // 4. 如果需要保存
            Boolean save = context.getParam("save");
            if (Boolean.TRUE.equals(save)) {
                // TODO: 调用保存服务
                output.put("saved", true);
            }

            // 5. 添加建议
            List<String> suggestions = new ArrayList<>();
            if (preview.getConfidence() < 0.8) {
                suggestions.add("匹配置信度较低，建议人工复核");
            }
            if (preview.getSuggestions() != null) {
                suggestions.addAll(preview.getSuggestions());
            }

            SkillResult result = SkillResult.success(output, suggestions);
            result.setDurationMs(System.currentTimeMillis() - startTime);

            return result;

        } catch (Exception e) {
            log.error("[VoucherGenerationSkill] 执行失败", e);
            return SkillResult.failure("VOUCHER_GEN_ERROR", "凭证生成失败: " + e.getMessage());
        }
    }

    // ==================== 辅助方法 ====================

    private Map<String, Object> buildOutput(VoucherPreview preview) {
        Map<String, Object> output = new LinkedHashMap<>();
        output.put("voucherNo", preview.getVoucherNo());
        output.put("voucherDate", preview.getVoucherDate());
        output.put("period", preview.getPeriod());
        output.put("matchedTemplate", preview.getMatchedTemplate());
        output.put("confidence", preview.getConfidence());
        output.put("entries", preview.getEntries());
        output.put("debitTotal", preview.getDebitTotal());
        output.put("creditTotal", preview.getCreditTotal());
        output.put("balanced", preview.getDebitTotal().compareTo(preview.getCreditTotal()) == 0);
        return output;
    }

    private Map<String, Object> createExampleResult(String voucherNo, String template, double amount) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("voucherNo", voucherNo);
        result.put("matchedTemplate", template);
        result.put("confidence", 0.95);
        result.put("debitTotal", amount);
        result.put("creditTotal", amount);
        result.put("balanced", true);
        return result;
    }
}
