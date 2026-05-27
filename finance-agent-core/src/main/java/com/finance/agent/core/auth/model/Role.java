//package com.finance.agent.core.auth.model;
//
//import lombok.AllArgsConstructor;
//import lombok.Builder;
//import lombok.Data;
//import lombok.NoArgsConstructor;
//
//import java.util.ArrayList;
//import java.util.List;
//
///**
// * 角色定义
// */
//@Data
//@Builder
//@NoArgsConstructor
//@AllArgsConstructor
//public class Role {
//
//    /**
//     * 角色编码
//     */
//    private String roleCode;
//
//    /**
//     * 角色名称
//     */
//    private String roleName;
//
//    /**
//     * 角色描述
//     */
//    private String description;
//
//    /**
//     * 角色类型
//     */
//    private RoleType type;
//
//    /**
//     * 权限列表
//     */
//    @Builder.Default
//    private List<Permission> permissions = new ArrayList<>();
//
//    /**
//     * 数据权限范围
//     */
//    private DataScope dataScope;
//
//    /**
//     * 金额权限限制
//     */
//    private AmountLimit amountLimit;
//
//    /**
//     * 是否系统内置角色
//     */
//    @Builder.Default
//    private boolean builtIn = false;
//
//    /**
//     * 角色类型枚举
//     */
//    public enum RoleType {
//        /**
//         * 功能角色
//         */
//        FUNCTIONAL("功能角色"),
//
//        /**
//         * 数据角色
//         */
//        DATA("数据角色"),
//
//        /**
//         * 管理角色
//         */
//        ADMINISTRATIVE("管理角色");
//
//        private final String label;
//
//        RoleType(String label) {
//            this.label = label;
//        }
//
//        public String getLabel() {
//            return label;
//        }
//    }
//
//    /**
//     * 是否拥有某个权限
//     */
//    public boolean hasPermission(String permissionCode) {
//        return permissions.stream()
//                .anyMatch(p -> p.getCode().equals(permissionCode));
//    }
//
//    /**
//     * 是否拥有某个权限（带资源）
//     */
//    public boolean hasPermission(String permissionCode, String resource) {
//        return permissions.stream()
//                .anyMatch(p -> p.getCode().equals(permissionCode)
//                        && (p.getResource() == null || p.getResource().equals(resource)));
//    }
//}
