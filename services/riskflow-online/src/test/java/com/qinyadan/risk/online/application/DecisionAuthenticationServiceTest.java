package com.qinyadan.risk.online.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.decision.DecisionRequest;
import java.util.List;
import org.junit.jupiter.api.Test;

class DecisionAuthenticationServiceTest {
    private final CredentialScope trusted =
            new CredentialScope(
                    "credential-a",
                    "tenant-a",
                    "workspace-a",
                    "app-a",
                    "environment-a",
                    "API_KEY",
                    List.of("decision.evaluate"),
                    100,
                    1000);
    private final DecisionAuthenticationService service =
            new DecisionAuthenticationService((keyId, secret) -> trusted);

    @Test
    void injectsTrustedScopeWhenBodyDoesNotDeclareScope() {
        DecisionRequest request = new DecisionRequest();

        service.authenticate("RiskFlowKey rfk_key:secret-a", request);

        assertEquals("tenant-a", request.getTenantId());
        assertEquals("workspace-a", request.getWorkspaceId());
        assertEquals("app-a", request.getAppId());
        assertEquals("environment-a", request.getEnvironment());
    }

    @Test
    void rejectsBodyScopeThatConflictsWithCredential() {
        DecisionRequest request = new DecisionRequest();
        request.setTenantId("tenant-b");

        assertThrows(
                DecisionAccessDeniedException.class,
                () -> service.authenticate("RiskFlowKey rfk_key:secret-a", request));
    }

    @Test
    void rejectsMissingCredential() {
        assertThrows(
                DecisionAuthenticationException.class,
                () -> service.authenticate(null, new DecisionRequest()));
    }
}
