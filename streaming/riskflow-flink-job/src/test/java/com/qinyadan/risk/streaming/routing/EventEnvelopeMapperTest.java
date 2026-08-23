package com.qinyadan.risk.streaming.routing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import com.qinyadan.risk.contracts.event.Event;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.LoginEvent;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EventEnvelopeMapperTest {
    @Test
    void preservesTrustedScopeAndMapsPayload() {
        EventEnvelope envelope =
                new EventEnvelope(
                        "event-1",
                        "tenant-a",
                        "workspace-a",
                        "app-a",
                        "PROD",
                        "subject-a",
                        "LOGIN",
                        "v1",
                        System.currentTimeMillis(),
                        Map.of("success", false, "ip", "192.0.2.1"));
        envelope.setRequestId("request-1");

        Event mapped = new EventEnvelopeMapper().map(envelope);

        LoginEvent login = assertInstanceOf(LoginEvent.class, mapped);
        assertEquals("tenant-a", login.getTenantId());
        assertEquals("workspace-a", login.getWorkspaceId());
        assertEquals("subject-a", login.getUserId());
        assertEquals("192.0.2.1", login.getIp());
    }
}
