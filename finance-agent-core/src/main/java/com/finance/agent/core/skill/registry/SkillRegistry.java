package com.finance.agent.core.skill.registry;

import com.finance.agent.core.skill.Skill;
import com.finance.agent.core.skill.Skill.SkillCategory;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 技能注册中心
 *
 * 管理所有可用的技能，提供查询和获取能力
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SkillRegistry {

    private final List<Skill> skills;

    /**
     * 按ID索引
     */
    private final Map<String, Skill> skillById = new HashMap<>();

    /**
     * 按分类索引
     */
    private final Map<SkillCategory, List<Skill>> skillByCategory = new EnumMap<>(SkillCategory.class);

    @PostConstruct
    public void init() {
        log.info("初始化技能注册中心...");

        for (Skill skill : skills) {
            register(skill);
        }

        log.info("技能注册完成，共注册{}个技能", skillById.size());
        for (SkillCategory category : skillByCategory.keySet()) {
            log.info("  - {}: {}个技能", category.getLabel(), skillByCategory.get(category).size());
        }
    }

    /**
     * 注册技能
     */
    public void register(Skill skill) {
        skillById.put(skill.getSkillId(), skill);

        skillByCategory.computeIfAbsent(skill.getCategory(), k -> new ArrayList<>())
                .add(skill);

        log.debug("注册技能: {} [{}]", skill.getName(), skill.getSkillId());
    }

    /**
     * 根据ID获取技能
     */
    public Skill getSkill(String skillId) {
        return skillById.get(skillId);
    }

    /**
     * 获取所有技能
     */
    public List<Skill> getAllSkills() {
        return new ArrayList<>(skillById.values());
    }

    /**
     * 按分类获取技能
     */
    public List<Skill> getSkillsByCategory(SkillCategory category) {
        return skillByCategory.getOrDefault(category, Collections.emptyList());
    }

    /**
     * 获取所有技能签名（用于LLM理解）
     */
    public String getAllSkillSignatures() {
        StringBuilder sb = new StringBuilder();
        sb.append("# 可用技能列表\n\n");

        for (SkillCategory category : SkillCategory.values()) {
            List<Skill> categorySkills = skillByCategory.get(category);
            if (categorySkills != null && !categorySkills.isEmpty()) {
                sb.append("## ").append(category.getLabel()).append("\n\n");
                for (Skill skill : categorySkills) {
                    sb.append(skill.getSignature()).append("\n");
                }
            }
        }

        return sb.toString();
    }

    /**
     * 获取技能摘要（简化版，用于快速选择）
     */
    public String getSkillSummary() {
        StringBuilder sb = new StringBuilder();
        sb.append("| 技能ID | 名称 | 分类 | 描述 |\n");
        sb.append("|--------|------|------|------|\n");

        for (Skill skill : skillById.values()) {
            sb.append("| ").append(skill.getSkillId());
            sb.append(" | ").append(skill.getName());
            sb.append(" | ").append(skill.getCategory().getLabel());
            sb.append(" | ").append(skill.getDescription().split("\n")[0]);
            sb.append(" |\n");
        }

        return sb.toString();
    }

    /**
     * 检查技能是否存在
     */
    public boolean hasSkill(String skillId) {
        return skillById.containsKey(skillId);
    }

    /**
     * 获取技能数量
     */
    public int getSkillCount() {
        return skillById.size();
    }

    /**
     * 按关键词搜索技能
     */
    public List<Skill> searchSkills(String keyword) {
        String lowerKeyword = keyword.toLowerCase();

        return skillById.values().stream()
                .filter(skill ->
                        skill.getName().toLowerCase().contains(lowerKeyword) ||
                        skill.getDescription().toLowerCase().contains(lowerKeyword) ||
                        skill.getSkillId().toLowerCase().contains(lowerKeyword)
                )
                .collect(Collectors.toList());
    }
}
