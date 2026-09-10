package com.finance.agent.core.security;

/** Raised when tenant-owned data is accessed without an authenticated tenant context. */
public class MissingTenantContextException extends RuntimeException {

    public MissingTenantContextException() {
        super("Authenticated tenant context is required");
    }
}
