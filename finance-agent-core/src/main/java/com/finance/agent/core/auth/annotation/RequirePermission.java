package com.finance.agent.core.auth.annotation;

import java.lang.annotation.*;

/**
 * 权限检查注解
 *
 * 用于标记需要权限检查的方法或类
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {

    /**
     * 权限编码
     */
    String value();

    /**
     * 资源标识（可选）
     */
    String resource() default "";

    /**
     * 错误消息
     */
    String message() default "您没有执行此操作的权限";
}
