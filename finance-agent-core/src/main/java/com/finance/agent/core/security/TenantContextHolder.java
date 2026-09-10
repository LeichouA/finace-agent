package com.finance.agent.core.security;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Holds the immutable tenant context for code paths that cannot accept it as an explicit argument.
 * Explicit method parameters remain preferred. Every installed context is restored/cleared in a
 * finally block so pooled threads cannot leak one tenant into the next request.
 */
public final class TenantContextHolder {

    private static final ThreadLocal<TenantExecutionContext> HOLDER = new ThreadLocal<>();

    private TenantContextHolder() {
    }

    public static Optional<TenantExecutionContext> current() {
        return Optional.ofNullable(HOLDER.get());
    }

    public static TenantExecutionContext requireContext() {
        TenantExecutionContext context = HOLDER.get();
        if (context == null) {
            throw new MissingTenantContextException();
        }
        return context;
    }

    public static Scope install(TenantExecutionContext context) {
        Objects.requireNonNull(context, "context");
        TenantExecutionContext previous = HOLDER.get();
        HOLDER.set(context);
        return () -> {
            if (previous == null) {
                HOLDER.remove();
            } else {
                HOLDER.set(previous);
            }
        };
    }

    public static void runWith(TenantExecutionContext context, Runnable runnable) {
        try (Scope ignored = install(context)) {
            runnable.run();
        }
    }

    public static <T> T callWith(TenantExecutionContext context, Supplier<T> supplier) {
        try (Scope ignored = install(context)) {
            return supplier.get();
        }
    }

    @FunctionalInterface
    public interface Scope extends AutoCloseable {
        @Override
        void close();
    }
}
