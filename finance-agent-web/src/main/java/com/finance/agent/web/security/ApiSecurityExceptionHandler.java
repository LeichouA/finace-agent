package com.finance.agent.web.security;

import com.finance.agent.core.security.MissingTenantContextException;
import com.finance.agent.core.security.TenantAuthorizationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/** Maps authorization failures without exposing whether another tenant's object exists. */
@RestControllerAdvice
public class ApiSecurityExceptionHandler {

    @ExceptionHandler(MissingTenantContextException.class)
    ResponseEntity<Map<String, Object>> missingTenantContext() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "unauthenticated", "message", "Authenticated tenant context is required"));
    }

    @ExceptionHandler(TenantAuthorizationException.class)
    ResponseEntity<Map<String, Object>> authorizationDenied(TenantAuthorizationException exception) {
        HttpStatus status = "object_not_found".equals(exception.getReasonCode())
                ? HttpStatus.NOT_FOUND
                : HttpStatus.FORBIDDEN;
        return ResponseEntity.status(status).body(Map.of(
                "error", exception.getReasonCode(),
                "action", exception.getAction()));
    }
}
