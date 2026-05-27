package com.finance.agent.core.auth.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 数据权限范围
 *
 * 控制用户可以访问的数据范围
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DataScope {

    /**
     * 范围类型
     */
    private ScopeType type;

    /**
     * 科目范围（可访问的科目编码列表）
     */
    @Builder.Default
    private List<String> accountCodes = new ArrayList<>();

    /**
     * 部门范围（可访问的部门ID列表）
     */
    @Builder.Default
    private List<String> departmentIds = new ArrayList<>();

    /**
     * 项目范围（可访问的项目ID列表）
     */
    @Builder.Default
    private List<String> projectIds = new ArrayList<>();

    /**
     * 往来单位范围
     */
    @Builder.Default
    private List<String> counterparties = new ArrayList<>();

    /**
     * 会计期间范围（可访问的期间列表）
     */
    @Builder.Default
    private List<String> periods = new ArrayList<>();

    /**
     * 是否只读
     */
    @Builder.Default
    private boolean readOnly = false;

    /**
     * 数据范围类型枚举
     */
    public enum ScopeType {
        /**
         * 全部数据
         */
        ALL("全部数据"),

        /**
         * 本部门数据
         */
        DEPARTMENT("本部门数据"),

        /**
         * 本部门及下级部门
         */
        DEPARTMENT_TREE("本部门及下级"),

        /**
         * 仅本人数据
         */
        SELF("仅本人数据"),

        /**
         * 自定义范围
         */
        CUSTOM("自定义范围");

        private final String label;

        ScopeType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 创建全部数据权限
     */
    public static DataScope all() {
        return DataScope.builder()
                .type(ScopeType.ALL)
                .build();
    }

    /**
     * 创建部门数据权限
     */
    public static DataScope department(String departmentId) {
        return DataScope.builder()
                .type(ScopeType.DEPARTMENT)
                .departmentIds(List.of(departmentId))
                .build();
    }

    /**
     * 创建仅本人数据权限
     */
    public static DataScope self() {
        return DataScope.builder()
                .type(ScopeType.SELF)
                .build();
    }

    /**
     * 是否允许访问指定科目
     */
    public boolean canAccessAccount(String accountCode) {
        if (type == ScopeType.ALL) {
            return true;
        }
        return accountCodes != null && accountCodes.contains(accountCode);
    }

    /**
     * 是否允许访问指定部门
     */
    public boolean canAccessDepartment(String departmentId) {
        if (type == ScopeType.ALL) {
            return true;
        }
        return departmentIds != null && departmentIds.contains(departmentId);
    }
}
