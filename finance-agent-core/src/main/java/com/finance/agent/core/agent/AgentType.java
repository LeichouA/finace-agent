package com.finance.agent.core.agent;

/**
 * Agent 类型枚举
 *
 * 定义系统中所有的 Agent 类型，用于路由和协作调度
 */
public enum AgentType {

    /**
     * 凭证专家 - 小证
     */
    VOUCHER("voucher", "凭证专家", "小证"),

    /**
     * 报表专家 - 小表
     */
    REPORT("report", "报表专家", "小表"),

    /**
     * 税务专家 - 小税
     */
    TAX("tax", "税务专家", "小税"),

    /**
     * 查询专家 - 小查
     */
    QUERY("query", "查询专家", "小查"),

    /**
     * 审计专家 - 小审
     */
    AUDIT("audit", "审计专家", "小审"),

    /**
     * 供应商分析专家 - 小供
     */
    VENDOR("vendor", "供应商分析专家", "小供"),

    /**
     * 路由调度 - 小财（主入口）
     */
    ROUTER("router", "路由调度", "小财");

    private final String code;
    private final String name;
    private final String alias;

    AgentType(String code, String name, String alias) {
        this.code = code;
        this.name = name;
        this.alias = alias;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getAlias() {
        return alias;
    }

    /**
     * 根据 code 查找枚举
     */
    public static AgentType fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (AgentType type : values()) {
            if (type.code.equalsIgnoreCase(code) || type.name.equalsIgnoreCase(code) || type.alias.equalsIgnoreCase(code)) {
                return type;
            }
        }
        return null;
    }
}
