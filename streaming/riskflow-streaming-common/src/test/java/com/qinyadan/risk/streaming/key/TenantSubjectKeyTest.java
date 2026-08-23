package com.qinyadan.risk.streaming.key;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.qinyadan.risk.contracts.event.EventEnvelope;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TenantSubjectKeyTest {
    @Test
    void isolatesTheSameSubjectAcrossTenantAndEnvironmentScopes() {
        TenantSubjectKey tenantAProd = TenantSubjectKey.from(event("tenant-a", "PROD"));
        TenantSubjectKey tenantBProd = TenantSubjectKey.from(event("tenant-b", "PROD"));
        TenantSubjectKey tenantADev = TenantSubjectKey.from(event("tenant-a", "DEV"));

        assertNotEquals(tenantAProd, tenantBProd);
        assertNotEquals(tenantAProd, tenantADev);
        assertEquals(64, tenantAProd.subjectIdHash().length());
        assertNotEquals("same-user", tenantAProd.subjectIdHash());
    }

    @Test
    void rejectsAnIncompleteScope() {
        EventEnvelope event = event("tenant-a", "PROD");
        event.setWorkspaceId(null);

        assertThrows(IllegalArgumentException.class, () -> TenantSubjectKey.from(event));
    }

    private static EventEnvelope event(String tenantId, String environment) {
        EventEnvelope event =
                new EventEnvelope(
                        "event-1",
                        tenantId,
                        "workspace-1",
                        "app-1",
                        environment,
                        "same-user",
                        "LOGIN",
                        "v1",
                        System.currentTimeMillis(),
                        Map.of("success", false));
        return event;
    }
}
