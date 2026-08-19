package com.qinyadan.risk.control.credential.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.credential.CredentialResolveRequest;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialEntity;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialMapper;
import com.qinyadan.risk.control.credential.infrastructure.CredentialSecretGenerator;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CredentialResolutionApplicationServiceTest {
    private final ApiCredentialMapper mapper = mock(ApiCredentialMapper.class);
    private final CredentialSecretGenerator secrets = new CredentialSecretGenerator();
    private final CredentialResolutionApplicationService service =
            new CredentialResolutionApplicationService(mapper, secrets, new ObjectMapper());

    @Test
    void resolvesOnlyAnActiveMatchingApiKey() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class)))
                .thenReturn(credential("ACTIVE", "secret-a"));

        var resolved = service.resolve(new CredentialResolveRequest("rfk_key", "secret-a"));

        assertTrue(resolved.isPresent());
        assertEquals("tenant-a", resolved.orElseThrow().tenantId());
        assertEquals("environment-a", resolved.orElseThrow().environmentId());
        assertEquals(java.util.List.of("decision.evaluate"), resolved.orElseThrow().scopes());
    }

    @Test
    void rejectsWrongSecretAndRevokedCredentialWithoutScopeDisclosure() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class)))
                .thenReturn(credential("ACTIVE", "secret-a"));
        assertTrue(service.resolve(new CredentialResolveRequest("rfk_key", "wrong")).isEmpty());
        when(mapper.selectOne(any(LambdaQueryWrapper.class)))
                .thenReturn(credential("REVOKED", "secret-a"));
        assertTrue(service.resolve(new CredentialResolveRequest("rfk_key", "secret-a")).isEmpty());
    }

    private ApiCredentialEntity credential(String status, String secret) {
        ApiCredentialEntity value = new ApiCredentialEntity();
        value.setCredentialId("credential-a");
        value.setTenantId("tenant-a");
        value.setWorkspaceId("workspace-a");
        value.setAppId("app-a");
        value.setEnvironmentId("environment-a");
        value.setKeyId("rfk_key");
        value.setCredentialType("API_KEY");
        value.setSecretHash(secrets.hash(secret));
        value.setScopeJson("[\"decision.evaluate\"]");
        value.setRateLimitPerMinute(100);
        value.setRateLimitPerHour(1000);
        value.setValidFrom(LocalDateTime.now().minusMinutes(1));
        value.setValidTo(LocalDateTime.now().plusMinutes(1));
        value.setStatus(status);
        value.setRowStatus("ACTIVE");
        return value;
    }
}
