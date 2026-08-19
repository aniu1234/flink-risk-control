package com.qinyadan.risk.online.application;

import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.decision.DecisionRequest;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DecisionAuthenticationService {
    private static final String SCHEME = "RiskFlowKey ";
    private static final String DECISION_SCOPE = "decision.evaluate";

    private final DecisionCredentialResolver credentialResolver;

    public DecisionRequest authenticate(String authorization, DecisionRequest request) {
        if (request == null) throw new IllegalArgumentException("request must not be null");
        Credential credential = parse(authorization);
        CredentialScope trusted =
                credentialResolver.resolve(credential.keyId(), credential.clientSecret());
        if (!trusted.scopes().contains(DECISION_SCOPE)) {
            throw new DecisionAccessDeniedException(
                    "credential does not allow decision evaluation");
        }
        assertConsistent(request.getTenantId(), trusted.tenantId());
        assertConsistent(request.getWorkspaceId(), trusted.workspaceId());
        assertConsistent(request.getAppId(), trusted.appId());
        assertConsistent(request.getEnvironment(), trusted.environmentId());
        request.setTenantId(trusted.tenantId());
        request.setWorkspaceId(trusted.workspaceId());
        request.setAppId(trusted.appId());
        request.setEnvironment(trusted.environmentId());
        return request;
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
            throw new DecisionAccessDeniedException("request scope does not match credential");
        }
    }

    private record Credential(String keyId, String clientSecret) {}
}
