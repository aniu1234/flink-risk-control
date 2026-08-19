package com.qinyadan.risk.control.identity.application;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.qinyadan.risk.control.identity.infrastructure.MfaFactorEntity;
import com.qinyadan.risk.control.identity.infrastructure.MfaFactorMapper;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MfaAttemptRecorder {
    private final MfaFactorMapper factorMapper;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordInvalid(String factorId, String userId) {
        factorMapper.update(
                null,
                new LambdaUpdateWrapper<MfaFactorEntity>()
                        .setSql("invalid_count = invalid_count + 1")
                        .setSql(
                                "factor_status = CASE WHEN invalid_count + 1 >= 5 THEN 'LOCKED' ELSE factor_status END")
                        .set(MfaFactorEntity::getUpdatedAt, LocalDateTime.now())
                        .set(MfaFactorEntity::getUpdatedBy, userId)
                        .setSql("row_version = row_version + 1")
                        .eq(MfaFactorEntity::getMfaFactorId, factorId)
                        .eq(MfaFactorEntity::getUserId, userId)
                        .in(MfaFactorEntity::getFactorStatus, "DISABLED", "ENABLED")
                        .eq(MfaFactorEntity::getRowStatus, "ACTIVE"));
    }
}
