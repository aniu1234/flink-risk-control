package com.qinyadan.risk.control.release.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.entitlement.application.QuotaEntitlementApplicationService;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventMapper;
import com.qinyadan.risk.control.release.infrastructure.ConfigReleaseEntity;
import com.qinyadan.risk.control.release.infrastructure.ConfigReleaseMapper;
import com.qinyadan.risk.control.release.infrastructure.ReleaseRuntimeAckMapper;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotContentEntity;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotContentMapper;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotEntity;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleSetMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionMapper;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ReleaseApplicationServiceReliabilityTest {
    private final ConfigReleaseMapper releaseMapper = mock(ConfigReleaseMapper.class);
    private final RuntimeSnapshotMapper snapshotMapper = mock(RuntimeSnapshotMapper.class);
    private final RuntimeSnapshotContentMapper contentMapper =
            mock(RuntimeSnapshotContentMapper.class);
    private final OutboxEventMapper outboxMapper = mock(OutboxEventMapper.class);
    private ReleaseApplicationService service;

    @BeforeEach
    void setUp() {
        TableInfoHelper.initTableInfo(
                new MapperBuilderAssistant(new MybatisConfiguration(), "release-test"),
                ConfigReleaseEntity.class);
        service =
                new ReleaseApplicationService(
                        releaseMapper,
                        snapshotMapper,
                        contentMapper,
                        mock(ReleaseRuntimeAckMapper.class),
                        outboxMapper,
                        mock(RuleSetMapper.class),
                        mock(RuleDefinitionMapper.class),
                        mock(RuleVersionMapper.class),
                        mock(WorkspaceApplicationService.class),
                        mock(ApplicationApplicationService.class),
                        mock(EnvironmentApplicationService.class),
                        mock(QuotaEntitlementApplicationService.class),
                        new ObjectMapper(),
                        60,
                        3);
    }

    @Test
    void retriesTimedOutPrepareWithABoundedAttemptAndNewOutboxKey() {
        LocalDateTime now = LocalDateTime.of(2026, 8, 23, 12, 0);
        ConfigReleaseEntity release = release("release-1", 1, 3, null);
        RuntimeSnapshotEntity snapshot = snapshot("snapshot-2", 2L);
        RuntimeSnapshotContentEntity content = content("snapshot-2");
        when(releaseMapper.selectList(any())).thenReturn(List.of(release));
        when(releaseMapper.update(any(), any())).thenReturn(1);
        when(snapshotMapper.selectById("snapshot-2")).thenReturn(snapshot);
        when(contentMapper.selectById("snapshot-2")).thenReturn(content);

        int count = service.reconcileTimedOutReleases("tenant-1", now, 100);

        assertEquals(1, count);
        assertEquals("DEPLOYING", release.getReleaseStatus());
        assertEquals(2, release.getDeploymentAttemptCount());
        assertNotNull(release.getAckDeadlineAt());
        ArgumentCaptor<OutboxEventEntity> event = ArgumentCaptor.forClass(OutboxEventEntity.class);
        verify(outboxMapper).insert(event.capture());
        assertEquals("release-1:CONFIG_PREPARE_REQUESTED:2", event.getValue().getEventKey());
    }

    @Test
    void exhaustsRetriesAndCreatesAnAutomaticRollbackRelease() {
        LocalDateTime now = LocalDateTime.of(2026, 8, 23, 12, 0);
        ConfigReleaseEntity release = release("release-2", 3, 3, "snapshot-1");
        RuntimeSnapshotEntity stable = snapshot("snapshot-1", 1L);
        when(releaseMapper.selectList(any())).thenReturn(List.of(release));
        when(releaseMapper.update(any(), any())).thenReturn(1);
        when(snapshotMapper.selectById("snapshot-1")).thenReturn(stable);
        when(contentMapper.selectById("snapshot-1")).thenReturn(content("snapshot-1"));

        service.reconcileTimedOutReleases("tenant-1", now, 100);

        assertEquals("FAILED", release.getReleaseStatus());
        assertNotNull(release.getRollbackReleaseId());
        ArgumentCaptor<ConfigReleaseEntity> rollback =
                ArgumentCaptor.forClass(ConfigReleaseEntity.class);
        verify(releaseMapper).insert(rollback.capture());
        assertEquals("ROLLBACK", rollback.getValue().getReleaseType());
        assertEquals("snapshot-1", rollback.getValue().getTargetRuntimeSnapshotId());
        assertEquals("release-2", rollback.getValue().getRollbackOfReleaseId());
    }

    private static ConfigReleaseEntity release(
            String releaseId, int attempts, int maxAttempts, String sourceSnapshotId) {
        ConfigReleaseEntity release = new ConfigReleaseEntity();
        release.setReleaseId(releaseId);
        release.setReleaseNo(releaseId);
        release.setTenantId("tenant-1");
        release.setWorkspaceId("workspace-1");
        release.setAppId("app-1");
        release.setEnvironmentId("PROD");
        release.setRuleSetId("rules-1");
        release.setReleaseType("FULL");
        release.setReleaseStatus("DEPLOYING");
        release.setSourceRuntimeSnapshotId(sourceSnapshotId);
        release.setTargetRuntimeSnapshotId("snapshot-2");
        release.setRolloutPlanJson("{\"expectedRuntimeCount\":1}");
        release.setDeploymentStage("PREPARE");
        release.setDeploymentAttemptCount(attempts);
        release.setMaxDeploymentAttempts(maxAttempts);
        release.setAckTimeoutSeconds(60);
        release.setAckDeadlineAt(LocalDateTime.of(2026, 8, 23, 11, 59));
        release.setAutoRollback(true);
        release.setRowStatus("ACTIVE");
        release.setUpdatedBy("operator-1");
        release.setRowVersion(1L);
        return release;
    }

    private static RuntimeSnapshotEntity snapshot(String snapshotId, long version) {
        RuntimeSnapshotEntity snapshot = new RuntimeSnapshotEntity();
        snapshot.setSnapshotId(snapshotId);
        snapshot.setSnapshotVersion(version);
        snapshot.setContentUri("db://runtime_snapshot_content/" + snapshotId);
        snapshot.setContentSha256("checksum");
        return snapshot;
    }

    private static RuntimeSnapshotContentEntity content(String snapshotId) {
        RuntimeSnapshotContentEntity content = new RuntimeSnapshotContentEntity();
        content.setSnapshotId(snapshotId);
        content.setContentJson("{}");
        return content;
    }
}
