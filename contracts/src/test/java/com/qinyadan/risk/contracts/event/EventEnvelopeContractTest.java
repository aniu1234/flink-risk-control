package com.qinyadan.risk.contracts.event;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EventEnvelopeContractTest {

    @Test
    void acceptsACompleteTenantScopedEvent() {
        EventEnvelope envelope = new EventEnvelope(
                "evt_1", "tenant_1", "workspace_1", "app_1", "prod",
                "subject_1", "LOGIN", "v1", 1700000000000L,
                Map.of("success", true)
        );

        assertDoesNotThrow(envelope::validate);
    }

    @Test
    void rejectsAnEventWithoutTenantBoundary() {
        EventEnvelope envelope = new EventEnvelope();
        envelope.setEventId("evt_1");
        envelope.setEventType("LOGIN");

        assertThrows(IllegalArgumentException.class, envelope::validate);
    }
}
