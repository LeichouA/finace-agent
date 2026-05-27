package com.finance.agent.core.auth.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 授权上下文
 *
 * 在Agent执行过程中传递的权限信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthContext {

    /**
     * 当前用户
     */
    private User user;

    /**
     * 当前会话ID
     */
    private String sessionId;

    /**
     * 请求来源
     */
    private String source;

    /**
     * 客户端IP
     */
    private String clientIp;

    /**
     * 请求时间
     */
    private LocalDateTime requestTime;

    /**
     * 是否已认证
     */
    @Builder.Default
    private boolean authenticated = false;

    /**
     * 扩展属性
     */
    @Builder.Default
    private java.util.Map<String, Object> attributes = new java.util.HashMap<>();

    /**
     * 获取用户ID
     */
    public String getUserId() {
        return user != null ? user.getUserId() : null;
    }

    /**
     * 获取用户名
     */
    public String getUsername() {
        return user != null ? user.getUsername() : "anonymous";
    }

    /**
     * 是否是管理员
     */
    public boolean isAdmin() {
        return user != null && user.isAdmin();
    }

    /**
     * 设置属性
     */
    public void setAttribute(String key, Object value) {
        if (attributes == null) {
            attributes = new java.util.HashMap<>();
        }
        attributes.put(key, value);
    }

    /**
     * 获取属性
     */
    @SuppressWarnings("unchecked")
    public <T> T getAttribute(String key) {
        if (attributes == null) {
            return null;
        }
        return (T) attributes.get(key);
    }

    /**
     * 创建匿名上下文
     */
    public static AuthContext anonymous() {
        return AuthContext.builder()
                .authenticated(false)
                .requestTime(LocalDateTime.now())
                .build();
    }

    /**
     * 创建系统上下文（用于系统内部调用）
     */
    public static AuthContext system() {
        User systemUser = User.builder()
                .userId("SYSTEM")
                .username("system")
                .displayName("系统")
                .level(User.UserLevel.ADMIN)
                .status(User.UserStatus.ACTIVE)
                .build();

        return AuthContext.builder()
                .user(systemUser)
                .authenticated(true)
                .source("SYSTEM")
                .requestTime(LocalDateTime.now())
                .build();
    }
}
