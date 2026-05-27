//package com.finance.agent.core.auth.interceptor;
//
//import com.finance.agent.core.auth.annotation.*;
//import com.finance.agent.core.auth.model.*;
//import com.finance.agent.core.auth.service.AuthService;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.aspectj.lang.ProceedingJoinPoint;
//import org.aspectj.lang.annotation.Around;
//import org.aspectj.lang.annotation.Aspect;
//import org.aspectj.lang.reflect.MethodSignature;
//import org.springframework.core.annotation.Order;
//import org.springframework.stereotype.Component;
//
//import java.lang.reflect.Method;
//import java.lang.reflect.Parameter;
//import java.math.BigDecimal;
//import java.util.Arrays;
//
///**
// * 权限检查切面
// *
// * 拦截带有权限注解的方法，执行权限校验
// */
//@Slf4j
//@Aspect
//@Component
//@Order(1)
//@RequiredArgsConstructor
//public class PermissionAspect {
//
//    private final AuthService authService;
//
//    /**
//     * 权限上下文持有者（ThreadLocal存储当前用户）
//     */
//    private static final ThreadLocal<AuthContext> contextHolder = new ThreadLocal<>();
//
//    /**
//     * 设置当前权限上下文
//     */
//    public static void setContext(AuthContext context) {
//        contextHolder.set(context);
//    }
//
//    /**
//     * 获取当前权限上下文
//     */
//    public static AuthContext getContext() {
//        return contextHolder.get();
//    }
//
//    /**
//     * 清除权限上下文
//     */
//    public static void clearContext() {
//        contextHolder.remove();
//    }
//
//    // ==================== 权限检查 ====================
//
//    /**
//     * 检查 @RequirePermission 注解
//     */
//    @Around("@annotation(requirePermission)")
//    public Object checkPermission(ProceedingJoinPoint joinPoint, RequirePermission requirePermission) throws Throwable {
//        String userId = getCurrentUserId();
//
//        String permission = requirePermission.value();
//        String resource = requirePermission.resource();
//
//        boolean hasPermission;
//        if (resource.isEmpty()) {
//            hasPermission = authService.hasPermission(userId, permission);
//        } else {
//            hasPermission = authService.hasPermission(userId, permission, resource);
//        }
//
//        if (!hasPermission) {
//            log.warn("[PermissionAspect] 权限不足: userId={}, permission={}", userId, permission);
//            throw new PermissionDeniedException(requirePermission.message(), permission);
//        }
//
//        return joinPoint.proceed();
//    }
//
//    /**
//     * 检查 @SkillPermission 注解
//     * 注意: 使用 @within 而不是 @target，避免强制 CGLIB 代理所有 bean
//     */
//    @Around("@within(skillPermission)")
//    public Object checkSkillPermission(ProceedingJoinPoint joinPoint, SkillPermission skillPermission) throws Throwable {
//        String userId = getCurrentUserId();
//
//        // 1. 检查权限编码
//        String[] permissions = skillPermission.permissions();
//        if (permissions.length > 0) {
//            boolean hasAny = Arrays.stream(permissions)
//                    .anyMatch(p -> authService.hasPermission(userId, p));
//
//            if (!hasAny) {
//                log.warn("[PermissionAspect] Skill权限不足: userId={}, skillId={}", userId, skillPermission.skillId());
//                throw new PermissionDeniedException(skillPermission.message(), permissions);
//            }
//        }
//
//        // 2. 检查角色
//        String[] roles = skillPermission.roles();
//        if (roles.length > 0) {
//            User user = authService.getUser(userId);
//            boolean hasRole = Arrays.stream(roles).anyMatch(user::hasRole);
//
//            if (!hasRole) {
//                log.warn("[PermissionAspect] 角色不足: userId={}, requiredRoles={}", userId, roles);
//                throw new PermissionDeniedException(skillPermission.message(), "ROLE");
//            }
//        }
//
//        // 3. 检查用户级别
//        User user = authService.getUser(userId);
//        if (user != null) {
//            User.UserLevel minLevel = User.UserLevel.valueOf(skillPermission.minLevel());
//            if (!user.getLevel().isAtLeast(minLevel)) {
//                log.warn("[PermissionAspect] 用户级别不足: userId={}, level={}, minLevel={}",
//                        userId, user.getLevel(), minLevel);
//                throw new PermissionDeniedException(skillPermission.message(), "LEVEL");
//            }
//        }
//
//        return joinPoint.proceed();
//    }
//
//    /**
//     * 检查 @ToolPermission 注解
//     */
//    @Around("@annotation(toolPermission)")
//    public Object checkToolPermission(ProceedingJoinPoint joinPoint, ToolPermission toolPermission) throws Throwable {
//        String userId = getCurrentUserId();
//
//        // 1. 检查权限编码
//        String[] permissions = toolPermission.permissions();
//        if (permissions.length > 0) {
//            boolean hasAny = Arrays.stream(permissions)
//                    .anyMatch(p -> authService.hasPermission(userId, p));
//
//            if (!hasAny) {
//                log.warn("[PermissionAspect] Tool权限不足: userId={}, toolName={}", userId, toolPermission.toolName());
//                throw new PermissionDeniedException(toolPermission.message(), permissions);
//            }
//        }
//
//        // 2. 检查数据权限
//        if (toolPermission.checkDataScope()) {
//            String resourceType = toolPermission.dataResourceType();
//            // 从参数中提取资源ID
//            Object[] args = joinPoint.getArgs();
//            String resourceId = extractResourceId(args, joinPoint);
//
//            if (resourceId != null && !authService.canAccessData(userId, resourceType, resourceId)) {
//                log.warn("[PermissionAspect] 数据权限不足: userId={}, resourceType={}, resourceId={}",
//                        userId, resourceType, resourceId);
//                throw new PermissionDeniedException("您没有访问此数据的权限", "DATA_SCOPE");
//            }
//        }
//
//        // 3. 检查金额权限
//        if (toolPermission.checkAmount()) {
//            Object[] args = joinPoint.getArgs();
//            BigDecimal amount = extractAmount(args, joinPoint, toolPermission.amountParam());
//
//            if (amount != null && !authService.checkAmountLimit(userId, amount, null)) {
//                log.warn("[PermissionAspect] 金额权限不足: userId={}, amount={}", userId, amount);
//                throw new PermissionDeniedException("金额超出您的权限范围", "AMOUNT");
//            }
//        }
//
//        return joinPoint.proceed();
//    }
//
//    /**
//     * 检查 @AmountLimit 注解
//     */
//    @Around("@annotation(amountLimit)")
//    public Object checkAmountLimit(ProceedingJoinPoint joinPoint, com.finance.agent.core.auth.annotation.AmountLimit amountLimit) throws Throwable {
//        String userId = getCurrentUserId();
//
//        // 提取金额
//        Object[] args = joinPoint.getArgs();
//        BigDecimal amount = extractAmount(args, joinPoint, amountLimit.amountParam());
//
//        if (amount == null) {
//            return joinPoint.proceed();
//        }
//
//        // 检查金额限制
//        com.finance.agent.core.auth.model.AmountLimit userLimit = authService.getAmountLimit(userId);
//
//        if (!userLimit.isWithinSingleLimit(amount)) {
//            log.warn("[PermissionAspect] 单笔金额超限: userId={}, amount={}, limit={}",
//                    userId, amount, userLimit.getSingleTransactionLimit());
//
//            switch (amountLimit.onExceed()) {
//                case THROW_EXCEPTION:
//                    throw new AmountLimitExceededException(
//                            String.format("单笔金额 %.2f 超出您的限额 %.2f",
//                                    amount, userLimit.getSingleTransactionLimit()),
//                            amount,
//                            userLimit.getSingleTransactionLimit()
//                    );
//                case RETURN_NULL:
//                    return null;
//                case SUBMIT_APPROVAL:
//                    // TODO: 自动提交审批流程
//                    log.info("[PermissionAspect] 自动提交审批流程");
//                    break;
//            }
//        }
//
//        // 检查是否需要审批
//        if (amountLimit.requireApproval() && userLimit.needsApproval(amount)) {
//            log.info("[PermissionAspect] 金额需要审批: userId={}, amount={}", userId, amount);
//            // 可以在这里触发审批流程
//        }
//
//        return joinPoint.proceed();
//    }
//
//    // ==================== 辅助方法 ====================
//
//    private String getCurrentUserId() {
//        AuthContext context = getContext();
//        if (context == null || context.getUser() == null) {
//            throw new AuthenticationException("未认证的用户");
//        }
//        return context.getUser().getUserId();
//    }
//
//    /**
//     * 从方法参数中提取金额
//     */
//    private BigDecimal extractAmount(Object[] args, ProceedingJoinPoint joinPoint, String paramName) {
//        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
//        Method method = signature.getMethod();
//        Parameter[] parameters = method.getParameters();
//
//        for (int i = 0; i < parameters.length; i++) {
//            if (parameters[i].getName().equals(paramName)) {
//                Object value = args[i];
//                return toBigDecimal(value);
//            }
//        }
//
//        // 尝试从Map或对象中提取
//        for (Object arg : args) {
//            if (arg instanceof java.util.Map) {
//                @SuppressWarnings("unchecked")
//                java.util.Map<String, Object> map = (java.util.Map<String, Object>) arg;
//                Object value = map.get(paramName);
//                if (value != null) {
//                    return toBigDecimal(value);
//                }
//            }
//        }
//
//        return null;
//    }
//
//    /**
//     * 从方法参数中提取资源ID
//     */
//    private String extractResourceId(Object[] args, ProceedingJoinPoint joinPoint) {
//        // 简化实现：查找名为 id, resourceId, code 的参数
//        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
//        Method method = signature.getMethod();
//        Parameter[] parameters = method.getParameters();
//
//        for (int i = 0; i < parameters.length; i++) {
//            String name = parameters[i].getName().toLowerCase();
//            if (name.contains("id") || name.contains("code")) {
//                Object value = args[i];
//                return value != null ? value.toString() : null;
//            }
//        }
//
//        return null;
//    }
//
//    private BigDecimal toBigDecimal(Object value) {
//        if (value == null) {
//            return null;
//        }
//        if (value instanceof BigDecimal) {
//            return (BigDecimal) value;
//        }
//        if (value instanceof Number) {
//            return new BigDecimal(value.toString());
//        }
//        if (value instanceof String) {
//            try {
//                return new BigDecimal((String) value);
//            } catch (NumberFormatException e) {
//                return null;
//            }
//        }
//        return null;
//    }
//}
