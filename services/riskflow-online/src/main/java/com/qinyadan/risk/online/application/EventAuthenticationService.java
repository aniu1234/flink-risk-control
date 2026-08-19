package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EventAuthenticationService {
    private static final String SCHEME = "RiskFlowKey ";
    private static final String INGEST_SCOPE = "event.ingest";
    private static final String REPLAY_SCOPE = "event.replay";

    private final DecisionCredentialResolver credentialResolver;

    public CredentialScope authenticate(String authorization, EventEnvelope event, boolean replay) {
        if (event == null) throw new IllegalArgumentException("event must not be null");
        CredentialScope trusted = authorize(authorization, replay ? REPLAY_SCOPE : INGEST_SCOPE);
        assertConsistent(event.getTenantId(), trusted.tenantId());
        assertConsistent(event.getWorkspaceId(), trusted.workspaceId());
        assertConsistent(event.getAppId(), trusted.appId());
        assertConsistent(event.getEnvironment(), trusted.environmentId());
        event.setTenantId(trusted.tenantId());
        event.setWorkspaceId(trusted.workspaceId());
        event.setAppId(trusted.appId());
        event.setEnvironment(trusted.environmentId());
        if (event.getSubjectType() == null || event.getSubjectType().isBlank())
            event.setSubjectType("USER");
        return trusted;
    }

    public CredentialScope authorizeRead(String authorization) {
        return authorize(authorization, INGEST_SCOPE);
    }

    private CredentialScope authorize(String authorization, String requiredScope) {
        Credential credential = parse(authorization);
        CredentialScope trusted =
                credentialResolver.resolve(credential.keyId(), credential.clientSecret());
        if (!trusted.scopes().contains(requiredScope)) {
            throw new DecisionAccessDeniedException("credential does not allow " + requiredScope);
        }
        return trusted;
    }

    private static Credential parse(String authorization) {
        if (authorization == null || !authorization.startsWith(SCHEME)) {
            throw new DecisionAuthenticationException("RiskFlowKey authorization is required");
        }
        String[] parts = authorization.substring(SCHEME.length()).trim().split(":", 2);
        if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
            throw new DecisionAuthenticationException("RiskFlowKey authorization is invalid");
        }
        return new Credential(parts[0], parts[1]);
    }

    private static void assertConsistent(String claimed, String trusted) {
        if (claimed != null && !claimed.isBlank() && !Objects.equals(claimed, trusted)) {
            throw new DecisionAccessDeniedException("event scope does not match credential");
        }
    }

    private record Credential(String keyId, String clientSecret) {}
}
