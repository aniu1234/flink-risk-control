package com.qinyadan.risk.online.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import java.util.List;
import org.junit.jupiter.api.Test;

class EventAuthenticationServiceTest {
    private final CredentialScope trusted =
            new CredentialScope(
                    "credential-a",
                    "tenant-a",
                    "workspace-a",
                    "app-a",
                    "environment-a",
                    "API_KEY",
                    List.of("event.ingest", "event.replay"),
                    100,
                    1000);
    private final EventAuthenticationService service =
            new EventAuthenticationService((keyId, secret) -> trusted);

    @Test
    void injectsCredentialScopeIntoTheEventEnvelope() {
        EventEnvelope event = new EventEnvelope();

        service.authenticate("RiskFlowKey rfk_key:secret-a", event, false);

        assertEquals("tenant-a", event.getTenantId());
        assertEquals("workspace-a", event.getWorkspaceId());
        assertEquals("app-a", event.getAppId());
        assertEquals("environment-a", event.getEnvironment());
    }

    @Test
    void rejectsAClaimedScopeThatDoesNotMatchTheCredential() {
        EventEnvelope event = new EventEnvelope();
        event.setAppId("app-b");

        assertThrows(
                DecisionAccessDeniedException.class,
                () -> service.authenticate("RiskFlowKey rfk_key:secret-a", event, false));
    }

    @Test
    void requiresTheDedicatedReplayPermission() {
        CredentialScope ingestOnly =
                new CredentialScope(
                        "credential-a",
                        "tenant-a",
                        "workspace-a",
                        "app-a",
                        "environment-a",
                        "API_KEY",
                        List.of("event.ingest"),
                        100,
                        1000);
        EventAuthenticationService ingestService =
                new EventAuthenticationService((keyId, secret) -> ingestOnly);

        assertThrows(
                DecisionAccessDeniedException.class,
                () ->
                        ingestService.authenticate(
                                "RiskFlowKey rfk_key:secret-a", new EventEnvelope(), true));
    }
}
