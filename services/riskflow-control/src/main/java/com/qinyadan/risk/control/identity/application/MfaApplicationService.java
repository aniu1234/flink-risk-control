package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.identity.api.MfaStatusView;
import com.qinyadan.risk.control.identity.api.StepUpGrantView;
import com.qinyadan.risk.control.identity.api.TotpEnrollmentView;
import com.qinyadan.risk.control.identity.infrastructure.AccountRecoveryCodeEntity;
import com.qinyadan.risk.control.identity.infrastructure.AccountRecoveryCodeMapper;
import com.qinyadan.risk.control.identity.infrastructure.MfaFactorEntity;
import com.qinyadan.risk.control.identity.infrastructure.MfaFactorMapper;
import com.qinyadan.risk.control.identity.infrastructure.MfaSecretProtector;
import com.qinyadan.risk.control.identity.infrastructure.MfaStepUpGrantEntity;
import com.qinyadan.risk.control.identity.infrastructure.MfaStepUpGrantMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.id.RiskIds;
import dev.samstevens.totp.code.DefaultCodeGenerator;
import dev.samstevens.totp.code.DefaultCodeVerifier;
import dev.samstevens.totp.code.HashingAlgorithm;
import dev.samstevens.totp.recovery.RecoveryCodeGenerator;
import dev.samstevens.totp.secret.DefaultSecretGenerator;
import dev.samstevens.totp.time.SystemTimeProvider;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MfaApplicationService {
    private static final Set<String> ACTIONS =
            Set.of("TENANT_LIFECYCLE", "CREDENTIAL_ROTATE", "PRODUCTION_RELEASE");
    private static final SecureRandom RANDOM = new SecureRandom();
    private final MfaFactorMapper factorMapper;
    private final MfaStepUpGrantMapper grantMapper;
    private final AccountRecoveryCodeMapper recoveryCodeMapper;
    private final MfaSecretProtector secretProtector;
    private final MfaAttemptRecorder attemptRecorder;

    public MfaStatusView status(TenantContext context) {
        requireContext(context);
        MfaFactorEntity factor =
                factorMapper.selectOne(
                        new LambdaQueryWrapper<MfaFactorEntity>()
                                .eq(MfaFactorEntity::getUserId, context.getSubjectId())
                                .eq(MfaFactorEntity::getFactorType, "TOTP")
                                .eq(MfaFactorEntity::getFactorStatus, "ENABLED")
                                .eq(MfaFactorEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(MfaFactorEntity::getPrimary)
                                .last("LIMIT 1"));
        if (factor == null) return new MfaStatusView(false, null, null, null);
        return new MfaStatusView(
                true, factor.getMfaFactorId(), factor.getFactorName(), factor.getLastUsedAt());
    }

    @Transactional
    public TotpEnrollmentView enrollTotp(
            TenantContext context, String factorName, String requestId, String traceId) {
        requireContext(context);
        Long enabled =
                factorMapper.selectCount(
                        new LambdaQueryWrapper<MfaFactorEntity>()
                                .eq(MfaFactorEntity::getUserId, context.getSubjectId())
                                .eq(MfaFactorEntity::getFactorType, "TOTP")
                                .eq(MfaFactorEntity::getFactorStatus, "ENABLED")
                                .eq(MfaFactorEntity::getRowStatus, "ACTIVE"));
        if (enabled != null && enabled > 0)
            throw new IllegalStateException("an enabled TOTP factor already exists");
        String secret = new DefaultSecretGenerator(32).generate();
        LocalDateTime now = LocalDateTime.now();
        MfaFactorEntity factor = new MfaFactorEntity();
        factor.setMfaFactorId(RiskIds.relationId());
        factor.setUserId(context.getSubjectId());
        factor.setFactorType("TOTP");
        factor.setFactorName(blank(factorName) ? "Authenticator" : factorName.trim());
        factor.setFactorSecretRef(secretProtector.protect(secret));
        factor.setFactorStatus("DISABLED");
        factor.setPrimary(false);
        factor.setInvalidCount(0);
        factor.setRowStatus("ACTIVE");
        factor.setCreatedAt(now);
        factor.setCreatedBy(context.getSubjectId());
        factor.setUpdatedAt(now);
        factor.setUpdatedBy(context.getSubjectId());
        factor.setRowVersion(1L);
        factor.setRequestId(requestId);
        factor.setTraceId(traceId);
        factor.setSourceRequestId(requestId);
        factorMapper.insert(factor);
        recoveryCodeMapper.archiveActiveForUser(context.getSubjectId(), now);
        String[] recoveryCodes = new RecoveryCodeGenerator().generateCodes(10);
        for (String recoveryCode : recoveryCodes) {
            AccountRecoveryCodeEntity entity = new AccountRecoveryCodeEntity();
            entity.setRecoveryCodeId(RiskIds.relationId());
            entity.setUserId(context.getSubjectId());
            entity.setCodeHash(AccountRecoveryApplicationService.hashRecoveryCode(recoveryCode));
            entity.setExpiresAt(now.plusYears(1));
            entity.setRowStatus("ACTIVE");
            entity.setCreatedAt(now);
            entity.setCreatedBy(context.getSubjectId());
            entity.setUpdatedAt(now);
            entity.setUpdatedBy(context.getSubjectId());
            entity.setRowVersion(1L);
            entity.setRequestId(requestId);
            entity.setTraceId(traceId);
            recoveryCodeMapper.insert(entity);
        }
        String label = encode("RiskFlow:" + context.getSubjectId());
        String uri =
                "otpauth://totp/"
                        + label
                        + "?secret="
                        + secret
                        + "&issuer=RiskFlow&algorithm=SHA256&digits=6&period=30";
        return new TotpEnrollmentView(factor.getMfaFactorId(), secret, uri, List.of(recoveryCodes));
    }

    @Transactional
    public void activateTotp(TenantContext context, String factorId, String code) {
        MfaFactorEntity factor = requireFactor(context, factorId, "DISABLED");
        verify(factor, code);
        LocalDateTime now = LocalDateTime.now();
        factor.setFactorStatus("ENABLED");
        factor.setPrimary(true);
        factor.setVerifiedAt(now);
        factor.setLastUsedAt(now);
        factor.setInvalidCount(0);
        factor.setUpdatedAt(now);
        factor.setUpdatedBy(context.getSubjectId());
        factorMapper.updateById(factor);
    }

    @Transactional
    public StepUpGrantView createStepUp(
            TenantContext context,
            String identitySessionId,
            String action,
            String code,
            String requestId,
            String traceId) {
        requireContext(context);
        String normalizedAction = required(action, "action").toUpperCase();
        if (!ACTIONS.contains(normalizedAction))
            throw new IllegalArgumentException("unsupported step-up action");
        if (blank(identitySessionId))
            throw new IllegalStateException("identity session is required");
        MfaFactorEntity factor =
                factorMapper.selectOne(
                        new LambdaQueryWrapper<MfaFactorEntity>()
                                .eq(MfaFactorEntity::getUserId, context.getSubjectId())
                                .eq(MfaFactorEntity::getFactorType, "TOTP")
                                .eq(MfaFactorEntity::getFactorStatus, "ENABLED")
                                .eq(MfaFactorEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(MfaFactorEntity::getPrimary)
                                .last("LIMIT 1"));
        if (factor == null) throw new IllegalStateException("enabled TOTP factor is required");
        verify(factor, code);
        factor.setInvalidCount(0);
        factor.setLastUsedAt(LocalDateTime.now());
        factor.setUpdatedAt(LocalDateTime.now());
        factor.setUpdatedBy(context.getSubjectId());
        factorMapper.updateById(factor);

        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        LocalDateTime now = LocalDateTime.now();
        MfaStepUpGrantEntity grant = new MfaStepUpGrantEntity();
        grant.setGrantId(RiskIds.relationId());
        grant.setTenantId(context.getTenantId());
        grant.setUserId(context.getSubjectId());
        grant.setIdentitySessionId(identitySessionId);
        grant.setActionCode(normalizedAction);
        grant.setTokenHash(hash(token));
        grant.setExpiresAt(now.plusMinutes(5));
        grant.setRowStatus("ACTIVE");
        grant.setCreatedAt(now);
        grant.setCreatedBy(context.getSubjectId());
        grant.setUpdatedAt(now);
        grant.setUpdatedBy(context.getSubjectId());
        grant.setRowVersion(1L);
        grant.setRequestId(requestId);
        grant.setTraceId(traceId);
        grantMapper.insert(grant);
        return new StepUpGrantView(token, normalizedAction, grant.getExpiresAt());
    }

    @Transactional
    public void consumeStepUp(
            TenantContext context, String identitySessionId, String action, String token) {
        requireContext(context);
        String normalizedAction = required(action, "action").toUpperCase();
        if (!ACTIONS.contains(normalizedAction))
            throw new IllegalArgumentException("unsupported step-up action");
        if (blank(identitySessionId))
            throw new StepUpRequiredException(normalizedAction, "identity session is missing");
        if (blank(token))
            throw new StepUpRequiredException(normalizedAction, "step-up token is required");
        LocalDateTime now = LocalDateTime.now();
        int affected =
                grantMapper.consume(
                        hash(token.trim()),
                        context.getTenantId(),
                        context.getSubjectId(),
                        identitySessionId,
                        normalizedAction,
                        now);
        if (affected != 1) {
            throw new StepUpRequiredException(
                    normalizedAction, "step-up token is invalid, expired, or already consumed");
        }
    }

    private void verify(MfaFactorEntity factor, String code) {
        String normalized = required(code, "code");
        if (!normalized.matches("\\d{6}"))
            throw new IllegalArgumentException("TOTP code must contain 6 digits");
        DefaultCodeVerifier verifier =
                new DefaultCodeVerifier(
                        new DefaultCodeGenerator(HashingAlgorithm.SHA256),
                        new SystemTimeProvider());
        verifier.setTimePeriod(30);
        verifier.setAllowedTimePeriodDiscrepancy(1);
        if (!verifier.isValidCode(
                secretProtector.reveal(factor.getFactorSecretRef()), normalized)) {
            attemptRecorder.recordInvalid(factor.getMfaFactorId(), factor.getUserId());
            throw new IllegalArgumentException("TOTP code is invalid");
        }
    }

    private MfaFactorEntity requireFactor(TenantContext context, String factorId, String status) {
        requireContext(context);
        MfaFactorEntity factor =
                factorMapper.selectOne(
                        new LambdaQueryWrapper<MfaFactorEntity>()
                                .eq(MfaFactorEntity::getMfaFactorId, factorId)
                                .eq(MfaFactorEntity::getUserId, context.getSubjectId())
                                .eq(MfaFactorEntity::getFactorStatus, status)
                                .eq(MfaFactorEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (factor == null) throw new IllegalArgumentException("MFA factor not found");
        return factor;
    }

    private static String hash(String value) {
        try {
            return Base64.getUrlEncoder()
                    .withoutPadding()
                    .encodeToString(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("step-up token hashing failed", exception);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static void requireContext(TenantContext context) {
        if (context == null) throw new IllegalStateException("authenticated context is required");
    }

    private static String required(String value, String field) {
        if (blank(value)) throw new IllegalArgumentException(field + " must not be blank");
        return value.trim();
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
