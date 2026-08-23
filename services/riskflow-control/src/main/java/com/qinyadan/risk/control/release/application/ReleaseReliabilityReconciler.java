package com.qinyadan.risk.control.release.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.qinyadan.risk.control.tenant.infrastructure.TenantEntity;
import com.qinyadan.risk.control.tenant.infrastructure.TenantMapper;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "riskflow.release.reconciler.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class ReleaseReliabilityReconciler {
    private static final Logger LOG = LoggerFactory.getLogger(ReleaseReliabilityReconciler.class);
    private final ReleaseApplicationService releaseService;
    private final TenantMapper tenantMapper;
    private final int batchSize;

    public ReleaseReliabilityReconciler(
            ReleaseApplicationService releaseService,
            TenantMapper tenantMapper,
            @Value("${riskflow.release.reconciler.batch-size:100}") int batchSize) {
        this.releaseService = releaseService;
        this.tenantMapper = tenantMapper;
        this.batchSize = Math.max(1, Math.min(batchSize, 500));
    }

    @Scheduled(fixedDelayString = "${riskflow.release.reconciler.fixed-delay-ms:5000}")
    public void reconcile() {
        LocalDateTime now = LocalDateTime.now();
        tenantMapper
                .selectList(
                        new LambdaQueryWrapper<TenantEntity>()
                                .eq(TenantEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(TenantEntity::getTenantId))
                .forEach(tenant -> reconcileTenant(tenant.getTenantId(), now));
    }

    private void reconcileTenant(String tenantId, LocalDateTime now) {
        try {
            releaseService.reconcileTimedOutReleases(tenantId, now, batchSize);
        } catch (RuntimeException failure) {
            LOG.error(
                    "release reconciliation failed traceId=release-reconciler tenantId={}",
                    tenantId,
                    failure);
        }
    }
}
