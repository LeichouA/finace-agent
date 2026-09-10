package com.finance.agent.core.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable identity and tenant boundary for one authenticated request.
 *
 * <p>The values in this record must be produced by verified server-side identity data. They must
 * never be populated from an LLM tool argument or trusted directly from an HTTP request body.</p>
 */
public record TenantExecutionContext(
        long tenantId,
        long principalId,
        long membershipId,
        long legalEntityId,
        long ledgerId,
        long authorizationVersion,
        String subject,
        String requestId,
        Set<String> permissions) {

    public TenantExecutionContext {
        if (tenantId <= 0 || principalId <= 0 || membershipId <= 0
                || legalEntityId <= 0 || ledgerId <= 0) {
            throw new IllegalArgumentException("tenant, principal, membership, entity and ledger ids must be positive");
        }
        if (authorizationVersion <= 0) {
            throw new IllegalArgumentException("authorizationVersion must be positive");
        }
        subject = requireText(subject, "subject");
        requestId = requireText(requestId, "requestId");
        permissions = permissions == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(permissions));
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(Objects.requireNonNull(permission, "permission"));
    }

    public void requirePermission(String permission) {
        if (!hasPermission(permission)) {
            throw new TenantAuthorizationException("missing_permission", permission);
        }
    }

    /** Cache namespace that prevents equal business identifiers from colliding across tenants. */
    public String scopedKey(String resourceType, String resourceId) {
        return "tenant:" + tenantId + ":" + requireText(resourceType, "resourceType")
                + ":" + requireText(resourceId, "resourceId");
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}
