//package com.finance.agent.core.auth.service;
//
//import com.finance.agent.core.auth.model.*;
//import lombok.RequiredArgsConstructor;
//import lombok.extern.slf4j.Slf4j;
//import org.springframework.stereotype.Service;
//
//import java.math.BigDecimal;
//import java.util.*;
//import java.util.concurrent.ConcurrentHashMap;
//
///**
// * 权限服务
// *
// * 核心权限校验服务
// */
//@Slf4j
//@Service
//@RequiredArgsConstructor
//public class AuthService {
//
//    /**
//     * 用户缓存（实际应从数据库或外部系统加载）
//     */
//    private final Map<String, User> userCache = new ConcurrentHashMap<>();
//
//    /**
//     * 角色缓存
//     */
//    private final Map<String, Role> roleCache = new ConcurrentHashMap<>();
//
//    /**
//     * 用户角色映射
//     */
//    private final Map<String, Set<String>> userRoleMapping = new ConcurrentHashMap<>();
//
//    // ==================== 权限校验 ====================
//
//    /**
//     * 检查是否拥有权限
//     *
//     * @param userId       用户ID
//     * @param permissionCode 权限编码
//     * @return 是否有权限
//     */
//    public boolean hasPermission(String userId, String permissionCode) {
//        User user = getUser(userId);
//        if (user == null) {
//            return false;
//        }
//
//        // 管理员拥有所有权限
//        if (user.isAdmin()) {
//            return true;
//        }
//
//        // 检查用户角色是否包含该权限
//        Set<String> roleCodes = userRoleMapping.get(userId);
//        if (roleCodes == null || roleCodes.isEmpty()) {
//            return false;
//        }
//
//        for (String roleCode : roleCodes) {
//            Role role = roleCache.get(roleCode);
//            if (role != null && role.hasPermission(permissionCode)) {
//                return true;
//            }
//        }
//
//        return false;
//    }
//
//    /**
//     * 检查是否拥有指定资源的权限
//     */
//    public boolean hasPermission(String userId, String permissionCode, String resource) {
//        User user = getUser(userId);
//        if (user == null) {
//            return false;
//        }
//
//        if (user.isAdmin()) {
//            return true;
//        }
//
//        Set<String> roleCodes = userRoleMapping.get(userId);
//        if (roleCodes == null) {
//            return false;
//        }
//
//        for (String roleCode : roleCodes) {
//            Role role = roleCache.get(roleCode);
//            if (role != null && role.hasPermission(permissionCode, resource)) {
//                return true;
//            }
//        }
//
//        return false;
//    }
//
//    /**
//     * 检查是否可以使用指定Skill
//     */
//    public boolean canUseSkill(String userId, String skillId) {
//        String permissionCode = "skill:" + skillId;
//        return hasPermission(userId, permissionCode);
//    }
//
//    /**
//     * 检查是否可以使用指定Tool
//     */
//    public boolean canUseTool(String userId, String toolName) {
//        String permissionCode = "tool:" + toolName;
//        return hasPermission(userId, permissionCode);
//    }
//
//    /**
//     * 检查是否可以访问指定Agent
//     */
//    public boolean canAccessAgent(String userId, String agentType) {
//        String permissionCode = "agent:" + agentType;
//        return hasPermission(userId, permissionCode);
//    }
//
//    // ==================== 数据权限 ====================
//
//    /**
//     * 获取用户的数据权限范围
//     */
//    public DataScope getDataScope(String userId) {
//        User user = getUser(userId);
//        if (user == null) {
//            return DataScope.self();
//        }
//
//        if (user.isAdmin()) {
//            return DataScope.all();
//        }
//
//        // 合并所有角色的数据权限
//        DataScope mergedScope = DataScope.self();
//        Set<String> roleCodes = userRoleMapping.get(userId);
//
//        if (roleCodes != null) {
//            for (String roleCode : roleCodes) {
//                Role role = roleCache.get(roleCode);
//                if (role != null && role.getDataScope() != null) {
//                    mergedScope = mergeDataScope(mergedScope, role.getDataScope());
//                }
//            }
//        }
//
//        return mergedScope;
//    }
//
//    /**
//     * 检查数据权限
//     */
//    public boolean canAccessData(String userId, String resourceType, String resourceId) {
//        DataScope scope = getDataScope(userId);
//
//        // 根据资源类型检查
//        switch (resourceType.toLowerCase()) {
//            case "account":
//                return scope.canAccessAccount(resourceId);
//            case "department":
//                return scope.canAccessDepartment(resourceId);
//            default:
//                return scope.getType() == DataScope.ScopeType.ALL;
//        }
//    }
//
//    /**
//     * 合并数据权限范围
//     */
//    private DataScope mergeDataScope(DataScope scope1, DataScope scope2) {
//        if (scope1.getType() == DataScope.ScopeType.ALL
//                || scope2.getType() == DataScope.ScopeType.ALL) {
//            return DataScope.all();
//        }
//
//        DataScope merged = new DataScope();
//        merged.setType(DataScope.ScopeType.CUSTOM);
//
//        // 合并科目范围
//        Set<String> accounts = new HashSet<>();
//        if (scope1.getAccountCodes() != null) accounts.addAll(scope1.getAccountCodes());
//        if (scope2.getAccountCodes() != null) accounts.addAll(scope2.getAccountCodes());
//        merged.setAccountCodes(new ArrayList<>(accounts));
//
//        // 合并部门范围
//        Set<String> departments = new HashSet<>();
//        if (scope1.getDepartmentIds() != null) departments.addAll(scope1.getDepartmentIds());
//        if (scope2.getDepartmentIds() != null) departments.addAll(scope2.getDepartmentIds());
//        merged.setDepartmentIds(new ArrayList<>(departments));
//
//        return merged;
//    }
//
//    // ==================== 金额权限 ====================
//
//    /**
//     * 获取用户金额权限
//     */
//    public AmountLimit getAmountLimit(String userId) {
//        User user = getUser(userId);
//        if (user == null) {
//            return AmountLimit.defaults();
//        }
//
//        if (user.isAdmin()) {
//            return AmountLimit.unlimited();
//        }
//
//        // 取所有角色中最大的金额权限
//        AmountLimit maxLimit = AmountLimit.defaults();
//        Set<String> roleCodes = userRoleMapping.get(userId);
//
//        if (roleCodes != null) {
//            for (String roleCode : roleCodes) {
//                Role role = roleCache.get(roleCode);
//                if (role != null && role.getAmountLimit() != null) {
//                    maxLimit = mergeAmountLimit(maxLimit, role.getAmountLimit());
//                }
//            }
//        }
//
//        return maxLimit;
//    }
//
//    /**
//     * 检查金额是否在权限范围内
//     */
//    public boolean checkAmountLimit(String userId, BigDecimal amount, AmountLimit.BusinessType businessType) {
//        AmountLimit limit = getAmountLimit(userId);
//        return limit.isWithinSingleLimit(amount);
//    }
//
//    /**
//     * 检查是否需要审批
//     */
//    public boolean needsApproval(String userId, BigDecimal amount) {
//        AmountLimit limit = getAmountLimit(userId);
//        return limit.needsApproval(amount);
//    }
//
//    /**
//     * 检查用户是否可以审批指定金额
//     */
//    public boolean canApprove(String userId, BigDecimal amount) {
//        AmountLimit limit = getAmountLimit(userId);
//        return limit.canApprove(amount);
//    }
//
//    /**
//     * 合并金额权限（取较大值）
//     */
//    private AmountLimit mergeAmountLimit(AmountLimit limit1, AmountLimit limit2) {
//        AmountLimit merged = new AmountLimit();
//
//        merged.setSingleTransactionLimit(max(
//                limit1.getSingleTransactionLimit(),
//                limit2.getSingleTransactionLimit()
//        ));
//
//        merged.setDailyLimit(max(
//                limit1.getDailyLimit(),
//                limit2.getDailyLimit()
//        ));
//
//        merged.setVoucherAmountLimit(max(
//                limit1.getVoucherAmountLimit(),
//                limit2.getVoucherAmountLimit()
//        ));
//
//        merged.setApprovalLimit(max(
//                limit1.getApprovalLimit(),
//                limit2.getApprovalLimit()
//        ));
//
//        merged.setApprovalThreshold(min(
//                limit1.getApprovalThreshold(),
//                limit2.getApprovalThreshold()
//        ));
//
//        return merged;
//    }
//
//    private BigDecimal max(BigDecimal a, BigDecimal b) {
//        if (a == null) return b;
//        if (b == null) return a;
//        return a.max(b);
//    }
//
//    private BigDecimal min(BigDecimal a, BigDecimal b) {
//        if (a == null) return b;
//        if (b == null) return a;
//        return a.min(b);
//    }
//
//    // ==================== 用户管理 ====================
//
//    /**
//     * 获取用户
//     */
//    public User getUser(String userId) {
//        return userCache.get(userId);
//    }
//
//    /**
//     * 获取用户的角色列表
//     */
//    public List<Role> getUserRoles(String userId) {
//        Set<String> roleCodes = userRoleMapping.get(userId);
//        if (roleCodes == null) {
//            return Collections.emptyList();
//        }
//
//        List<Role> roles = new ArrayList<>();
//        for (String roleCode : roleCodes) {
//            Role role = roleCache.get(roleCode);
//            if (role != null) {
//                roles.add(role);
//            }
//        }
//        return roles;
//    }
//
//    /**
//     * 注册用户（用于初始化）
//     */
//    public void registerUser(User user) {
//        userCache.put(user.getUserId(), user);
//        log.info("注册用户: {} ({})", user.getUsername(), user.getUserId());
//    }
//
//    /**
//     * 注册角色
//     */
//    public void registerRole(Role role) {
//        roleCache.put(role.getRoleCode(), role);
//        log.info("注册角色: {} ({})", role.getRoleName(), role.getRoleCode());
//    }
//
//    /**
//     * 为用户分配角色
//     */
//    public void assignRole(String userId, String roleCode) {
//        userRoleMapping.computeIfAbsent(userId, k -> new HashSet<>()).add(roleCode);
//        log.info("为用户 {} 分配角色 {}", userId, roleCode);
//    }
//
//    /**
//     * 移除用户角色
//     */
//    public void removeRole(String userId, String roleCode) {
//        Set<String> roles = userRoleMapping.get(userId);
//        if (roles != null) {
//            roles.remove(roleCode);
//        }
//        log.info("移除用户 {} 的角色 {}", userId, roleCode);
//    }
//}
