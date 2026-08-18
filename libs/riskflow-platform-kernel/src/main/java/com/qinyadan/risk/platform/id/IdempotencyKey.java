package com.qinyadan.risk.platform.id;

import com.qinyadan.risk.platform.context.TenantContext;

import java.io.Serializable;
import java.util.Objects;

/** Tenant-scoped idempotency key used by synchronous and asynchronous paths. */
public final class IdempotencyKey implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String value;

    private IdempotencyKey(String value) {
        this.value = value;
    }

    public static IdempotencyKey of(TenantContext context, String requestId) {
        Objects.requireNonNull(context, "tenant context must not be null");
        if (requestId == null || requestId.trim().isEmpty()) {
            throw new IllegalArgumentException("requestId must not be blank");
        }
        return new IdempotencyKey(context.scopeKey() + ":" + requestId);
    }

    public String value() {
        return value;
    }

    @Override
    public String toString() {
        return value;
    }
}
