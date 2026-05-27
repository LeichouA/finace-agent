package com.finance.agent.core.auth.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class User {

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户名
     */
    private String username;

    /**
     * 显示名称
     */
    private String displayName;

    /**
     * 部门ID
     */
    private String departmentId;

    /**
     * 部门名称
     */
    private String departmentName;

    /**
     * 角色列表
     */
    @Builder.Default
    private List<String> roles = new ArrayList<>();

    /**
     * 用户级别
     */
    private UserLevel level;

    /**
     * 状态
     */
    private UserStatus status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 最后登录时间
     */
    private LocalDateTime lastLoginTime;

    /**
     * 用户级别枚举
     */
    public enum UserLevel {
        /**
         * 普通用户
         */
        NORMAL("普通用户", 1),

        /**
         * 主管
         */
        SUPERVISOR("主管", 2),

        /**
         * 经理
         */
        MANAGER("经理", 3),

        /**
         * 财务总监
         */
        CFO("财务总监", 4),

        /**
         * 系统管理员
         */
        ADMIN("系统管理员", 99);

        private final String label;
        private final int level;

        UserLevel(String label, int level) {
            this.label = label;
            this.level = level;
        }

        public String getLabel() {
            return label;
        }

        public int getLevel() {
            return level;
        }

        public boolean isAtLeast(UserLevel other) {
            return this.level >= other.level;
        }
    }

    /**
     * 用户状态枚举
     */
    public enum UserStatus {
        ACTIVE("正常"),
        DISABLED("禁用"),
        LOCKED("锁定");

        private final String label;

        UserStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 是否有某个角色
     */
    public boolean hasRole(String roleCode) {
        return roles != null && roles.contains(roleCode);
    }

    /**
     * 是否是管理员
     */
    public boolean isAdmin() {
        return level == UserLevel.ADMIN;
    }
}
