package com.finance.agent.core.skill;

import com.finance.agent.core.skill.model.SkillContext;
import com.finance.agent.core.skill.model.SkillResult;

import java.util.List;
import java.util.Map;

/**
 * 技能接口
 *
 * 定义Agent可执行的能力单元，每个Skill封装一个完整的业务能力
 */
public interface Skill {

    /**
     * 技能ID（唯一标识）
     */
    String getSkillId();

    /**
     * 技能名称
     */
    String getName();

    /**
     * 技能描述（用于LLM理解）
     */
    String getDescription();

    /**
     * 技能分类
     */
    SkillCategory getCategory();

    /**
     * 输入参数定义
     */
    List<SkillParam> getInputParams();

    /**
     * 输出定义
     */
    SkillOutput getOutput();

    /**
     * 执行前置条件（自然语言描述，用于LLM判断）
     */
    String getPrecondition();

    /**
     * 执行后置条件（执行成功后的预期状态）
     */
    String getPostcondition();

    /**
     * 执行示例（Few-shot）
     */
    List<SkillExample> getExamples();

    /**
     * 执行技能
     *
     * @param context 执行上下文
     * @return 执行结果
     */
    SkillResult execute(SkillContext context);

    /**
     * 验证输入参数
     */
    default boolean validateInput(Map<String, Object> params) {
        if (getInputParams() == null) {
            return true;
        }

        for (SkillParam param : getInputParams()) {
            if (param.isRequired() && !params.containsKey(param.getName())) {
                return false;
            }
        }
        return true;
    }

    /**
     * 获取技能签名（用于LLM理解）
     */
    default String getSignature() {
        StringBuilder sb = new StringBuilder();
        sb.append("## ").append(getName()).append("\n");
        sb.append(getDescription()).append("\n\n");

        sb.append("**输入参数:**\n");
        if (getInputParams() != null && !getInputParams().isEmpty()) {
            for (SkillParam param : getInputParams()) {
                sb.append("- ").append(param.getName());
                sb.append(" (").append(param.getType()).append(")");
                if (param.isRequired()) {
                    sb.append(" [必填]");
                }
                sb.append(": ").append(param.getDescription()).append("\n");
            }
        } else {
            sb.append("- 无\n");
        }

        sb.append("\n**输出:**\n");
        if (getOutput() != null) {
            sb.append("- ").append(getOutput().getDescription()).append("\n");
        }

        if (getPrecondition() != null && !getPrecondition().isEmpty()) {
            sb.append("\n**前置条件:** ").append(getPrecondition()).append("\n");
        }

        return sb.toString();
    }

    /**
     * 技能分类枚举
     */
    enum SkillCategory {
        VOUCHER("凭证处理"),
        QUERY("数据查询"),
        REPORT("报表生成"),
        AUDIT("审计检查"),
        TAX("税务处理"),
        ANALYSIS("财务分析"),
        WORKFLOW("工作流");

        private final String label;

        SkillCategory(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
