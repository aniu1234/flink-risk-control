package com.qinyadan.risk.platform.context;

/** Request-scoped holder for a context created by authentication infrastructure. */
public final class TenantContextHolder {
    public static final String REQUEST_ATTRIBUTE = TenantContextHolder.class.getName();

    private static final ThreadLocal<TenantContext> CURRENT = new ThreadLocal<>();

    private TenantContextHolder() {
    }

    public static void set(TenantContext context) {
        CURRENT.set(context);
    }

    public static TenantContext get() {
        return CURRENT.get();
    }

    public static TenantContext require() {
        TenantContext context = CURRENT.get();
        if (context == null) {
            throw new IllegalStateException("trusted tenant context is required");
        }
        return context;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
