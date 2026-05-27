package com.finance.agent.core.auth.annotation;

import java.lang.annotation.*;

/**
 * Skill权限注解
 *
 * 标记Skill需要的权限
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface SkillPermission {

    /**
     * Skill ID
     */
    String skillId();

    /**
     * 需要的权限编码列表（满足任一即可）
     */
    String[] permissions() default {};

    /**
     * 需要的角色列表（满足任一即可）
     */
    String[] roles() default {};

    /**
     * 最低用户级别
     */
    String minLevel() default "NORMAL";

    /**
     * 是否需要金额权限
     */
    boolean requireAmountCheck() default false;

    /**
     * 错误消息
     */
    String message() default "您没有使用此技能的权限";
}
