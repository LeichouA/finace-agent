package com.finance.agent.core.security;

/** Machine-readable authorization failure used by API exception mapping and audit logging. */
public class TenantAuthorizationException extends RuntimeException {

    private final String reasonCode;
    private final String action;

    public TenantAuthorizationException(String reasonCode, String action) {
        super("Authorization denied: " + reasonCode + " (" + action + ")");
        this.reasonCode = reasonCode;
        this.action = action;
    }

    public String getReasonCode() {
        return reasonCode;
    }

    public String getAction() {
        return action;
    }
}
