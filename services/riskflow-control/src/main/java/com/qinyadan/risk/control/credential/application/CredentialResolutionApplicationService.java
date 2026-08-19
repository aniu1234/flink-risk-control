package com.qinyadan.risk.control.credential.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.credential.CredentialResolveRequest;
import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialEntity;
import com.qinyadan.risk.control.credential.infrastructure.ApiCredentialMapper;
import com.qinyadan.risk.control.credential.infrastructure.CredentialSecretGenerator;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CredentialResolutionApplicationService {
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final ApiCredentialMapper credentialMapper;
    private final CredentialSecretGenerator secretGenerator;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public Optional<CredentialScope> resolve(CredentialResolveRequest request) {
        if (request == null || blank(request.keyId()) || blank(request.clientSecret()))
            return Optional.empty();
        ApiCredentialEntity credential =
                credentialMapper.selectOne(
                        new LambdaQueryWrapper<ApiCredentialEntity>()
                                .eq(ApiCredentialEntity::getKeyId, request.keyId())
                                .eq(ApiCredentialEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (!active(credential) || !secretMatches(credential, request.clientSecret()))
            return Optional.empty();
        return Optional.of(
                new CredentialScope(
                        credential.getCredentialId(),
                        credential.getTenantId(),
                        credential.getWorkspaceId(),
                        credential.getAppId(),
                        credential.getEnvironmentId(),
                        credential.getCredentialType(),
                        scopes(credential.getScopeJson()),
                        credential.getRateLimitPerMinute(),
                        credential.getRateLimitPerHour()));
    }

    private boolean secretMatches(ApiCredentialEntity credential, String clientSecret) {
        byte[] expected = credential.getSecretHash().getBytes(StandardCharsets.US_ASCII);
        byte[] actual = secretGenerator.hash(clientSecret).getBytes(StandardCharsets.US_ASCII);
        return MessageDigest.isEqual(expected, actual);
    }

    private List<String> scopes(String value) {
        if (blank(value)) return List.of();
        try {
            return objectMapper.readValue(value, STRING_LIST);
        } catch (JsonProcessingException invalidScope) {
            throw new IllegalStateException("credential scope is invalid", invalidScope);
        }
    }

    private static boolean active(ApiCredentialEntity credential) {
        if (credential == null
                || !"ACTIVE".equals(credential.getStatus())
                || !"API_KEY".equals(credential.getCredentialType())
                || blank(credential.getSecretHash())) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        return (credential.getValidFrom() == null || !credential.getValidFrom().isAfter(now))
                && (credential.getValidTo() == null || credential.getValidTo().isAfter(now));
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
