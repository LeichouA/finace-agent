package com.finance.agent.core.auth.audit;

import com.finance.agent.core.auth.audit.AuditLog.OperationType;

import java.lang.annotation.*;

/**
 * 审计注解
 *
 * 标记需要记录审计日志的方法
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface Auditable {

    /**
     * 操作类型
     */
    OperationType value();

    /**
     * 操作描述
     */
    String description() default "";

    /**
     * 是否记录请求参数
     */
    boolean logParams() default true;

    /**
     * 是否记录响应结果
     */
    boolean logResult() default true;

    /**
     * 敏感字段（不记录的字段名）
     */
    String[] sensitiveFields() default {};
}
