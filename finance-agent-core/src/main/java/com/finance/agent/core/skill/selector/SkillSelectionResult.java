package com.finance.agent.core.skill.selector;

import com.finance.agent.core.skill.Skill;
import lombok.Data;

import java.util.HashMap;
import java.util.Map;

/**
 * 技能选择结果
 */
@Data
public class SkillSelectionResult {

    /**
     * 选中的技能ID
     */
    private String selectedSkillId;

    /**
     * 选中的技能对象
     */
    private Skill selectedSkill;

    /**
     * 选择置信度 (0-1)
     */
    private double confidence;

    /**
     * 选择理由
     */
    private String reasoning;

    /**
     * 是否需要澄清
     */
    private boolean needsClarification;

    /**
     * 澄清问题
     */
    private String clarificationQuestion;

    /**
     * 提取的参数
     */
    private Map<String, Object> extractedParams = new HashMap<>();

    /**
     * 是否成功选择技能
     */
    public boolean hasSkill() {
        return selectedSkill != null;
    }

    /**
     * 是否高置信度
     */
    public boolean isHighConfidence() {
        return confidence >= 0.8;
    }
}
