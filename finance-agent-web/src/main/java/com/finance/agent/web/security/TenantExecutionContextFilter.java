package com.finance.agent.web.security;

import com.finance.agent.core.security.TenantContextHolder;
import com.finance.agent.core.security.TenantExecutionContext;
import com.finance.agent.core.security.TenantAuthorizationException;
import com.finance.agent.core.security.TenantIdentityResolver;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Converts verified JWT claims into the immutable context used by services, caches and MyBatis.
 *
 * <p>This filter runs after bearer-token authentication. Consequently the tenant claims consumed
 * here are cryptographically protected claims, not request headers or request-body values.</p>
 */
@Component
public class TenantExecutionContextFilter extends OncePerRequestFilter {

    private final TenantIdentityResolver tenantIdentityResolver;

    public TenantExecutionContextFilter(TenantIdentityResolver tenantIdentityResolver) {
        this.tenantIdentityResolver = tenantIdentityResolver;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        Authentication authentication = org.springframework.security.core.context.SecurityContextHolder
                .getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwtAuthentication)
                || !authentication.isAuthenticated()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            TenantExecutionContext context = tenantIdentityResolver.resolve(
                    requiredIssuer(jwtAuthentication),
                    jwtAuthentication.getToken().getSubject(),
                    positiveLong(jwtAuthentication, "tenant_id"),
                    positiveLong(jwtAuthentication, "legal_entity_id"),
                    positiveLong(jwtAuthentication, "ledger_id"),
                    UUID.randomUUID().toString());
            try (TenantContextHolder.Scope ignored = TenantContextHolder.install(context)) {
                filterChain.doFilter(request, response);
            }
        } catch (IllegalArgumentException ex) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Access token lacks valid tenant claims");
        } catch (TenantAuthorizationException ex) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Tenant membership or ledger scope denied");
        }
    }

    private long positiveLong(JwtAuthenticationToken authentication, String claimName) {
        Object value = authentication.getToken().getClaims().get(claimName);
        long parsed;
        if (value instanceof Number number) {
            parsed = number.longValue();
        } else if (value instanceof String text) {
            try {
                parsed = Long.parseLong(text);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid claim: " + claimName, ex);
            }
        } else {
            throw new IllegalArgumentException("Missing claim: " + claimName);
        }
        if (parsed <= 0) {
            throw new IllegalArgumentException("Claim must be positive: " + claimName);
        }
        return parsed;
    }

    private String requiredIssuer(JwtAuthenticationToken authentication) {
        if (authentication.getToken().getIssuer() == null) {
            throw new IllegalArgumentException("Missing claim: iss");
        }
        return authentication.getToken().getIssuer().toString();
    }

}
