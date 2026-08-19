package com.qinyadan.risk.platform.context;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.qinyadan.risk.platform.id.IdempotencyKey;
import org.junit.jupiter.api.Test;

class TenantContextTest {

    @Test
    void buildsAStableScopeAndRejectsMismatchedScope() {
        TenantContext context =
                TenantContext.fromTrustedClaims(
                        "tenant_1", "workspace_1", "app_1", "prod", "subject_1");

        assertEquals("tenant_1:workspace_1:app_1:prod", context.scopeKey());
        assertTrue(context.sameScope("tenant_1", "workspace_1", "app_1", "prod"));
        assertFalse(context.sameScope("tenant_2", "workspace_1", "app_1", "prod"));
    }

    @Test
    void createsTenantScopedIdempotencyKey() {
        TenantContext context =
                TenantContext.fromTrustedClaims(
                        "tenant_1", "workspace_1", "app_1", "prod", "subject_1");

        assertEquals(
                "tenant_1:workspace_1:app_1:prod:req_1",
                IdempotencyKey.of(context, "req_1").value());
        assertThrows(IllegalArgumentException.class, () -> IdempotencyKey.of(context, " "));
    }
}
