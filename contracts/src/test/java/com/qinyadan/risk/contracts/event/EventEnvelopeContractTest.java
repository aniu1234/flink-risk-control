package com.qinyadan.risk.contracts.event;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class EventEnvelopeContractTest {

    @Test
    void acceptsACompleteTenantScopedEvent() {
        EventEnvelope envelope =
                new EventEnvelope(
                        "evt_1",
                        "tenant_1",
                        "workspace_1",
                        "app_1",
                        "prod",
                        "subject_1",
                        "LOGIN",
                        "v1",
                        1700000000000L,
                        Map.of("success", true));

        assertDoesNotThrow(envelope::validate);
    }

    @Test
    void rejectsAnEventWithoutTenantBoundary() {
        EventEnvelope envelope = new EventEnvelope();
        envelope.setEventId("evt_1");
        envelope.setEventType("LOGIN");

        assertThrows(IllegalArgumentException.class, envelope::validate);
    }

    @Test
    void reportsVersionedPayloadErrorsWithoutThrowingAwayTheEnvelope() {
        EventEnvelope envelope =
                new EventEnvelope(
                        "evt_2",
                        "tenant_1",
                        "workspace_1",
                        "app_1",
                        "prod",
                        "subject_1",
                        "ORDER",
                        "v1",
                        1700000000000L,
                        Map.of("orderId", "order_1", "amount", -1));

        var errors = EventEnvelopeValidator.validate(envelope, 1700000000000L);

        assertEquals("ORDER_AMOUNT_INVALID", errors.get(0).code());
    }

    @Test
    void rejectsAnUnsupportedSchemaVersion() {
        EventEnvelope envelope =
                new EventEnvelope(
                        "evt_3",
                        "tenant_1",
                        "workspace_1",
                        "app_1",
                        "prod",
                        "subject_1",
                        "LOGIN",
                        "v2",
                        1700000000000L,
                        Map.of("success", true));

        assertThrows(IllegalArgumentException.class, envelope::validate);
    }

    @Test
    void reportsAMissingEventTypeWithoutThrowing() {
        EventEnvelope envelope = new EventEnvelope();
        envelope.setEventId("evt_4");
        envelope.setOccurredAt(1700000000000L);

        var errors =
                assertDoesNotThrow(() -> EventEnvelopeValidator.validate(envelope, 1700000000000L));

        assertEquals(
                true,
                errors.stream().anyMatch(error -> "EVENT_TYPE_REQUIRED".equals(error.code())));
    }
}
