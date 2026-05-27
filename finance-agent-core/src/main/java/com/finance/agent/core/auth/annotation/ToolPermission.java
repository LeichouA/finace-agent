package com.finance.agent.core.auth.annotation;

import java.lang.annotation.*;

/**
 * Tool权限注解
 *
 * 标记Tool方法需要的权限
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ToolPermission {

    /**
     * Tool名称
     */
    String toolName();

    /**
     * 需要的权限编码列表（满足任一即可）
     */
    String[] permissions() default {};

    /**
     * 是否检查数据权限
     */
    boolean checkDataScope() default false;

    /**
     * 数据资源类型
     */
    String dataResourceType() default "";

    /**
     * 是否检查金额权限
     */
    boolean checkAmount() default false;

    /**
     * 金额参数名（从方法参数中提取）
     */
    String amountParam() default "amount";

    /**
     * 错误消息
     */
    String message() default "您没有使用此工具的权限";
}
