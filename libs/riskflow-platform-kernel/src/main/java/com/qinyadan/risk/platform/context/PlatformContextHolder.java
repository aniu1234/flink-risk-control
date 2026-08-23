package com.qinyadan.risk.platform.context;

/** Request-scoped holder for a platform identity created by authentication infrastructure. */
public final class PlatformContextHolder {
    public static final String REQUEST_ATTRIBUTE = PlatformContextHolder.class.getName();

    private static final ThreadLocal<PlatformContext> CURRENT = new ThreadLocal<>();

    private PlatformContextHolder() {}

    public static void set(PlatformContext context) {
        CURRENT.set(context);
    }

    public static PlatformContext get() {
        return CURRENT.get();
    }

    public static PlatformContext require() {
        PlatformContext context = CURRENT.get();
        if (context == null) {
            throw new IllegalStateException("trusted platform context is required");
        }
        return context;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
