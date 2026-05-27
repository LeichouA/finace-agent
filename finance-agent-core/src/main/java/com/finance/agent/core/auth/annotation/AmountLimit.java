package com.finance.agent.core.auth.annotation;

import java.lang.annotation.*;

/**
 * 金额限制注解
 *
 * 标记需要检查金额权限的方法
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface AmountLimit {

    /**
     * 金额参数名
     */
    String amountParam() default "amount";

    /**
     * 业务类型
     */
    String businessType() default "VOUCHER_CREATE";

    /**
     * 是否需要审批
     */
    boolean requireApproval() default false;

    /**
     * 超出限额时的处理方式
     */
    LimitAction onExceed() default LimitAction.THROW_EXCEPTION;

    /**
     * 限额动作枚举
     */
    enum LimitAction {
        /**
         * 抛出异常
         */
        THROW_EXCEPTION,

        /**
         * 返回null
         */
        RETURN_NULL,

        /**
         * 自动提交审批流程
         */
        SUBMIT_APPROVAL
    }
}
