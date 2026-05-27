package com.finance.agent.core.auth.interceptor;

/**
 * 权限拒绝异常
 */
public class PermissionDeniedException extends RuntimeException {

    private final String permissionCode;
    private final String[] permissionCodes;

    public PermissionDeniedException(String message, String permissionCode) {
        super(message);
        this.permissionCode = permissionCode;
        this.permissionCodes = null;
    }

    public PermissionDeniedException(String message, String[] permissionCodes) {
        super(message);
        this.permissionCode = null;
        this.permissionCodes = permissionCodes;
    }

    public String getPermissionCode() {
        return permissionCode;
    }

    public String[] getPermissionCodes() {
        return permissionCodes;
    }
}
