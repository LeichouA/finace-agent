package com.finance.agent.core.auth.audit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 审计日志实体
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLog {

    /**
     * 日志ID
     */
    private String logId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户名
     */
    private String username;

    /**
     * 会话ID
     */
    private String sessionId;

    /**
     * 操作类型
     */
    private OperationType operationType;

    /**
     * 操作目标类型
     */
    private String targetType;

    /**
     * 操作目标ID
     */
    private String targetId;

    /**
     * 操作描述
     */
    private String description;

    /**
     * 请求参数（JSON）
     */
    private String requestParams;

    /**
     * 响应结果（JSON）
     */
    private String responseResult;

    /**
     * 操作状态
     */
    private OperationStatus status;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 涉及金额
     */
    private java.math.BigDecimal amount;

    /**
     * 客户端IP
     */
    private String clientIp;

    /**
     * 请求来源
     */
    private String source;

    /**
     * 执行耗时（毫秒）
     */
    private Long durationMs;

    /**
     * 操作时间
     */
    private LocalDateTime operationTime;

    /**
     * 操作类型枚举
     */
    public enum OperationType {
        /**
         * 凭证生成
         */
        VOUCHER_CREATE("凭证生成"),

        /**
         * 凭证删除
         */
        VOUCHER_DELETE("凭证删除"),

        /**
         * 凭证审核
         */
        VOUCHER_AUDIT("凭证审核"),

        /**
         * 数据查询
         */
        DATA_QUERY("数据查询"),

        /**
         * 报表生成
         */
        REPORT_GENERATE("报表生成"),

        /**
         * 税务计算
         */
        TAX_CALCULATE("税务计算"),

        /**
         * 审计操作
         */
        AUDIT("审计操作"),

        /**
         * 用户登录
         */
        LOGIN("用户登录"),

        /**
         * 用户登出
         */
        LOGOUT("用户登出"),

        /**
         * 权限变更
         */
        PERMISSION_CHANGE("权限变更"),

        /**
         * 系统配置
         */
        SYSTEM_CONFIG("系统配置");

        private final String label;

        OperationType(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    /**
     * 操作状态枚举
     */
    public enum OperationStatus {
        SUCCESS("成功"),
        FAILURE("失败"),
        PARTIAL("部分成功");

        private final String label;

        OperationStatus(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }
}
