package com.qinyadan.risk.control.release.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.entitlement.application.QuotaEntitlementApplicationService;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventEntity;
import com.qinyadan.risk.control.outbox.infrastructure.OutboxEventMapper;
import com.qinyadan.risk.control.release.api.CreateReleaseRequest;
import com.qinyadan.risk.control.release.api.ReleaseAckRequest;
import com.qinyadan.risk.control.release.api.ReleaseViews.ReleaseView;
import com.qinyadan.risk.control.release.api.ReleaseViews.RuntimeAckView;
import com.qinyadan.risk.control.release.api.ReleaseViews.SnapshotView;
import com.qinyadan.risk.control.release.infrastructure.ConfigReleaseEntity;
import com.qinyadan.risk.control.release.infrastructure.ConfigReleaseMapper;
import com.qinyadan.risk.control.release.infrastructure.ReleaseRuntimeAckEntity;
import com.qinyadan.risk.control.release.infrastructure.ReleaseRuntimeAckMapper;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotContentEntity;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotContentMapper;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotEntity;
import com.qinyadan.risk.control.release.infrastructure.RuntimeSnapshotMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleSetEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleSetMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionMapper;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReleaseApplicationService {
    private final ConfigReleaseMapper releaseMapper;
    private final RuntimeSnapshotMapper snapshotMapper;
    private final RuntimeSnapshotContentMapper contentMapper;
    private final ReleaseRuntimeAckMapper ackMapper;
    private final OutboxEventMapper outboxEventMapper;
    private final RuleSetMapper ruleSetMapper;
    private final RuleDefinitionMapper ruleDefinitionMapper;
    private final RuleVersionMapper ruleVersionMapper;
    private final WorkspaceApplicationService workspaceService;
    private final ApplicationApplicationService applicationService;
    private final EnvironmentApplicationService environmentService;
    private final QuotaEntitlementApplicationService quotaEntitlementService;
    private final ObjectMapper objectMapper;
    private final int defaultAckTimeoutSeconds;
    private final int defaultMaxDeploymentAttempts;

    public ReleaseApplicationService(
            ConfigReleaseMapper releaseMapper,
            RuntimeSnapshotMapper snapshotMapper,
            RuntimeSnapshotContentMapper contentMapper,
            ReleaseRuntimeAckMapper ackMapper,
            OutboxEventMapper outboxEventMapper,
            RuleSetMapper ruleSetMapper,
            RuleDefinitionMapper ruleDefinitionMapper,
            RuleVersionMapper ruleVersionMapper,
            WorkspaceApplicationService workspaceService,
            ApplicationApplicationService applicationService,
            EnvironmentApplicationService environmentService,
            QuotaEntitlementApplicationService quotaEntitlementService,
            ObjectMapper objectMapper,
            @Value("${riskflow.release.ack-timeout-seconds:60}") int defaultAckTimeoutSeconds,
            @Value("${riskflow.release.max-deployment-attempts:3}")
                    int defaultMaxDeploymentAttempts) {
        this.releaseMapper = releaseMapper;
        this.snapshotMapper = snapshotMapper;
        this.contentMapper = contentMapper;
        this.ackMapper = ackMapper;
        this.outboxEventMapper = outboxEventMapper;
        this.ruleSetMapper = ruleSetMapper;
        this.ruleDefinitionMapper = ruleDefinitionMapper;
        this.ruleVersionMapper = ruleVersionMapper;
        this.workspaceService = workspaceService;
        this.applicationService = applicationService;
        this.environmentService = environmentService;
        this.quotaEntitlementService = quotaEntitlementService;
        this.objectMapper = objectMapper;
        this.defaultAckTimeoutSeconds = bounded(defaultAckTimeoutSeconds, 10, 3600);
        this.defaultMaxDeploymentAttempts = bounded(defaultMaxDeploymentAttempts, 1, 10);
    }

    @Transactional
    public ReleaseView create(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            CreateReleaseRequest request,
            String operatorId,
            String requestId,
            String traceId) {
        validateScope(tenantId, workspaceId, appId, environmentId);
        require(request == null ? null : request.ruleSetId(), "ruleSetId");
        requireRuleSet(tenantId, workspaceId, appId, environmentId, request.ruleSetId());
        String releaseType =
                request.releaseType() == null || request.releaseType().isBlank()
                        ? "FULL"
                        : request.releaseType().trim().toUpperCase();
        if (!releaseType.matches("FULL|INCREMENTAL|ROLLBACK|HOT_FIX")) {
            throw new IllegalArgumentException("releaseType is invalid");
        }
        int expected = request.expectedRuntimeCount() == null ? 1 : request.expectedRuntimeCount();
        if (expected <= 0)
            throw new IllegalArgumentException("expectedRuntimeCount must be positive");
        int ackTimeoutSeconds =
                bounded(
                        request.ackTimeoutSeconds() == null
                                ? defaultAckTimeoutSeconds
                                : request.ackTimeoutSeconds(),
                        10,
                        3600);
        int maxDeploymentAttempts =
                bounded(
                        request.maxDeploymentAttempts() == null
                                ? defaultMaxDeploymentAttempts
                                : request.maxDeploymentAttempts(),
                        1,
                        10);

        LocalDateTime now = LocalDateTime.now();
        ConfigReleaseEntity release = new ConfigReleaseEntity();
        release.setReleaseId(RiskIds.releaseId());
        release.setTenantId(tenantId);
        release.setWorkspaceId(workspaceId);
        release.setAppId(appId);
        release.setEnvironmentId(environmentId);
        release.setRuleSetId(request.ruleSetId());
        release.setReleaseNo(release.getReleaseId());
        release.setReleaseType(releaseType);
        release.setReleaseStatus("DRAFT");
        release.setRolloutPlanJson(writeJson(Map.of("expectedRuntimeCount", expected)));
        release.setDeploymentAttemptCount(0);
        release.setMaxDeploymentAttempts(maxDeploymentAttempts);
        release.setAckTimeoutSeconds(ackTimeoutSeconds);
        release.setAutoRollback(request.autoRollback() == null || request.autoRollback());
        release.setApproveChannel("NATIVE");
        release.setReleaseNote(request.releaseNote());
        release.setRowStatus("ACTIVE");
        release.setCreatedAt(now);
        release.setCreatedBy(operatorId);
        release.setUpdatedAt(now);
        release.setUpdatedBy(operatorId);
        release.setRowVersion(1L);
        release.setRequestId(requestId);
        release.setTraceId(traceId);
        releaseMapper.insert(release);
        return toView(release);
    }

    @Transactional
    public ReleaseView validate(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseId,
            String operatorId,
            String requestId,
            String traceId) {
        ConfigReleaseEntity release =
                requireRelease(tenantId, workspaceId, appId, environmentId, releaseId);
        var runtimeEnvironment =
                environmentService.get(tenantId, workspaceId, appId, environmentId);
        if (!"DRAFT".equals(release.getReleaseStatus())
                && !"FAILED".equals(release.getReleaseStatus())) {
            throw new IllegalStateException(
                    "release cannot be validated from status: " + release.getReleaseStatus());
        }
        RuleSetEntity set =
                requireRuleSet(tenantId, workspaceId, appId, environmentId, release.getRuleSetId());
        List<RuleDefinitionEntity> rules =
                ruleDefinitionMapper.selectList(
                        new LambdaQueryWrapper<RuleDefinitionEntity>()
                                .eq(RuleDefinitionEntity::getTenantId, tenantId)
                                .eq(RuleDefinitionEntity::getWorkspaceId, workspaceId)
                                .eq(RuleDefinitionEntity::getAppId, appId)
                                .eq(RuleDefinitionEntity::getEnvironmentId, environmentId)
                                .eq(RuleDefinitionEntity::getRuleSetId, set.getRuleSetId())
                                .eq(RuleDefinitionEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(RuleDefinitionEntity::getRuleCode));
        if (rules.isEmpty()) throw new IllegalArgumentException("rule set has no active rules");

        List<Map<String, Object>> snapshotRules = new ArrayList<>();
        for (RuleDefinitionEntity rule : rules) {
            if (rule.getCurrentVersionNo() == null || rule.getCurrentVersionNo() <= 0) {
                throw new IllegalArgumentException(
                        "rule has no draft version: " + rule.getRuleCode());
            }
            RuleVersionEntity version =
                    ruleVersionMapper.selectOne(
                            new LambdaQueryWrapper<RuleVersionEntity>()
                                    .eq(RuleVersionEntity::getTenantId, tenantId)
                                    .eq(RuleVersionEntity::getWorkspaceId, workspaceId)
                                    .eq(RuleVersionEntity::getAppId, appId)
                                    .eq(RuleVersionEntity::getEnvironmentId, environmentId)
                                    .eq(RuleVersionEntity::getRuleId, rule.getRuleId())
                                    .eq(RuleVersionEntity::getVersionNo, rule.getCurrentVersionNo())
                                    .eq(RuleVersionEntity::getStatus, "APPROVED")
                                    .eq(RuleVersionEntity::getRowStatus, "ACTIVE")
                                    .last("LIMIT 1"));
            if (version == null)
                throw new IllegalArgumentException(
                        "rule version is not approved: " + rule.getRuleCode());
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("ruleId", rule.getRuleId());
            item.put("ruleCode", rule.getRuleCode());
            item.put("ruleType", rule.getRuleType());
            item.put("priority", rule.getPriority());
            item.put("actionRecommendation", rule.getActionRecommendation());
            item.put("riskLevel", rule.getRiskLevel());
            item.put("riskScoreWeight", rule.getRiskScoreWeight());
            item.put("versionNo", version.getVersionNo());
            item.put("dslLanguage", version.getDslLanguage());
            item.put("dslText", version.getDslText());
            item.put("compiledChecksum", version.getCompiledChecksum());
            item.put("featureRefs", readFeatureRefs(version.getFeatureRefsJson()));
            snapshotRules.add(item);
        }

        long snapshotVersion = nextSnapshotVersion(tenantId, workspaceId, appId, environmentId);
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("schemaVersion", "runtime-profile.v1");
        payload.put("snapshotVersion", snapshotVersion);
        payload.put("tenantId", tenantId);
        payload.put("workspaceId", workspaceId);
        payload.put("appId", appId);
        payload.put("environmentId", environmentId);
        payload.put("failPolicy", runtimeEnvironment.failPolicy());
        payload.put("staticFailAction", runtimeEnvironment.staticFailAction());
        payload.put("decisionTimeoutMs", runtimeEnvironment.decisionTimeoutMs());
        payload.put(
                "quotaPolicy",
                quotaEntitlementService.resolve(tenantId, workspaceId, appId, environmentId));
        payload.put(
                "eventQuotaPolicy",
                quotaEntitlementService.resolveEvent(tenantId, workspaceId, appId, environmentId));
        payload.put("ruleSetId", set.getRuleSetId());
        payload.put("rules", snapshotRules);
        String contentJson = writeJson(payload);
        String checksum = sha256(contentJson);

        RuntimeSnapshotEntity snapshot = new RuntimeSnapshotEntity();
        snapshot.setSnapshotId(RiskIds.snapshotId());
        snapshot.setTenantId(tenantId);
        snapshot.setWorkspaceId(workspaceId);
        snapshot.setAppId(appId);
        snapshot.setEnvironmentId(environmentId);
        snapshot.setReleaseId(releaseId);
        snapshot.setSnapshotVersion(snapshotVersion);
        snapshot.setSnapshotType("FULL");
        snapshot.setContentUri("db://runtime_snapshot_content/" + snapshot.getSnapshotId());
        snapshot.setContentSizeBytes((long) contentJson.getBytes(StandardCharsets.UTF_8).length);
        snapshot.setContentSha256(checksum);
        snapshot.setSchemaVersion("runtime-profile.v1");
        snapshot.setBuildId(RiskIds.snapshotId());
        snapshot.setSnapshotStatus("DRAFT");
        snapshot.setMaxRuleCount(snapshotRules.size());
        snapshot.setRuleSetCount(1);
        snapshot.setReleaseNote(release.getReleaseNote());
        snapshot.setCompiledAt(LocalDateTime.now());
        snapshot.setRowStatus("ACTIVE");
        snapshot.setCreatedAt(LocalDateTime.now());
        snapshot.setCreatedBy(operatorId);
        snapshot.setUpdatedAt(snapshot.getCreatedAt());
        snapshot.setUpdatedBy(operatorId);
        snapshot.setRowVersion(1L);
        snapshot.setRequestId(requestId);
        snapshot.setTraceId(traceId);
        snapshotMapper.insert(snapshot);

        RuntimeSnapshotContentEntity content = new RuntimeSnapshotContentEntity();
        content.setSnapshotId(snapshot.getSnapshotId());
        content.setContentJson(contentJson);
        content.setContentSha256(checksum);
        content.setCreatedAt(LocalDateTime.now());
        content.setCreatedBy(operatorId);
        content.setRowVersion(1L);
        contentMapper.insert(content);

        release.setTargetRuntimeSnapshotId(snapshot.getSnapshotId());
        release.setReleaseStatus("APPROVED");
        release.setUpdatedAt(LocalDateTime.now());
        release.setUpdatedBy(operatorId);
        release.setRowVersion(release.getRowVersion() + 1L);
        release.setRequestId(requestId);
        release.setTraceId(traceId);
        releaseMapper.updateById(release);
        return toView(release);
    }

    @Transactional
    public ReleaseView deploy(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseId,
            String operatorId,
            String requestId,
            String traceId) {
        ConfigReleaseEntity release =
                requireRelease(tenantId, workspaceId, appId, environmentId, releaseId);
        if (!"APPROVED".equals(release.getReleaseStatus())) {
            throw new IllegalStateException("only APPROVED release can deploy");
        }
        RuntimeSnapshotEntity snapshot = requireSnapshot(release.getTargetRuntimeSnapshotId());
        RuntimeSnapshotEntity activeSnapshot = findActiveSnapshot(release);
        snapshot.setSnapshotStatus("PUBLISHED");
        snapshot.setUpdatedAt(LocalDateTime.now());
        snapshot.setUpdatedBy(operatorId);
        snapshotMapper.updateById(snapshot);
        release.setReleaseStatus("DEPLOYING");
        release.setSourceRuntimeSnapshotId(
                activeSnapshot == null ? null : activeSnapshot.getSnapshotId());
        release.setDeploymentStage("PREPARE");
        release.setDeploymentAttemptCount(1);
        release.setAckDeadlineAt(LocalDateTime.now().plusSeconds(ackTimeoutSeconds(release)));
        release.setFailureCode(null);
        release.setFailureMessage(null);
        release.setUpdatedAt(LocalDateTime.now());
        release.setUpdatedBy(operatorId);
        release.setRequestId(requestId);
        release.setTraceId(traceId);
        releaseMapper.updateById(release);
        enqueueRuntimeCommand(
                release, snapshot, "CONFIG_PREPARE_REQUESTED", 1, operatorId, requestId, traceId);
        return toView(release);
    }

    @Transactional
    public ReleaseView acknowledge(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseId,
            ReleaseAckRequest request,
            String requestId,
            String traceId) {
        ConfigReleaseEntity release =
                requireRelease(tenantId, workspaceId, appId, environmentId, releaseId);
        require(request == null ? null : request.runtimeType(), "runtimeType");
        require(request == null ? null : request.instanceId(), "instanceId");
        require(request == null ? null : request.stage(), "stage");
        require(request == null ? null : request.status(), "status");
        String stage = normalizeAckStage(request.stage());
        String status = request.status().trim().toUpperCase();
        if (!status.matches("READY|ACTIVE|FAILED")) {
            throw new IllegalArgumentException("ACK status is invalid");
        }
        if (request.workspaceId() != null
                && !request.workspaceId().isBlank()
                && !workspaceId.equals(request.workspaceId())) {
            throw new IllegalArgumentException("ACK workspaceId does not match release scope");
        }
        ReleaseRuntimeAckEntity ack =
                ackMapper.selectOne(
                        new LambdaQueryWrapper<ReleaseRuntimeAckEntity>()
                                .eq(ReleaseRuntimeAckEntity::getReleaseId, releaseId)
                                .eq(ReleaseRuntimeAckEntity::getRuntimeType, request.runtimeType())
                                .eq(ReleaseRuntimeAckEntity::getInstanceId, request.instanceId())
                                .eq(ReleaseRuntimeAckEntity::getStage, stage)
                                .last("LIMIT 1"));
        if (!"DEPLOYING".equals(release.getReleaseStatus())) {
            if (ack != null && status.equalsIgnoreCase(ack.getStatus())) return toView(release);
            throw new IllegalStateException("release is not waiting for runtime acknowledgement");
        }
        LocalDateTime now = LocalDateTime.now();
        if (ack == null) {
            ack = new ReleaseRuntimeAckEntity();
            ack.setAckId(RiskIds.releaseAckId());
            ack.setReleaseId(releaseId);
            ack.setTenantId(tenantId);
            ack.setRuntimeType(request.runtimeType());
            ack.setInstanceId(request.instanceId());
            ack.setStage(stage);
            ack.setCreatedAt(now);
            ack.setCreatedBy(request.instanceId());
            ack.setRowVersion(1L);
            ack.setRowStatus("ACTIVE");
        }
        ack.setStatus(status);
        ack.setRuntimeVersion(request.runtimeVersion());
        ack.setMessage(request.message());
        ack.setReceivedAt(now);
        ack.setUpdatedAt(now);
        ack.setUpdatedBy(request.instanceId());
        ack.setRequestId(requestId);
        ack.setTraceId(traceId);
        if (ack.getCreatedAt().equals(now)) ackMapper.insert(ack);
        else ackMapper.updateById(ack);

        if ("FAILED".equals(status)) {
            handleAttemptFailure(
                    release,
                    "RUNTIME_" + stage + "_FAILED",
                    request.message(),
                    requestId,
                    traceId,
                    now);
        } else if ("READY".equals(status) && "READY".equals(stage)) {
            int expected = expectedRuntimeCount(release.getRolloutPlanJson());
            long readyCount =
                    ackMapper.selectCount(
                            new LambdaQueryWrapper<ReleaseRuntimeAckEntity>()
                                    .eq(ReleaseRuntimeAckEntity::getReleaseId, releaseId)
                                    .eq(ReleaseRuntimeAckEntity::getStage, "READY")
                                    .eq(ReleaseRuntimeAckEntity::getStatus, "READY"));
            if (readyCount >= expected) enqueueActivateCommand(release, requestId, traceId);
        } else if ("ACTIVE".equals(status) && "ACTIVE".equals(stage)) {
            int expected = expectedRuntimeCount(release.getRolloutPlanJson());
            long activeCount =
                    ackMapper.selectCount(
                            new LambdaQueryWrapper<ReleaseRuntimeAckEntity>()
                                    .eq(ReleaseRuntimeAckEntity::getReleaseId, releaseId)
                                    .eq(ReleaseRuntimeAckEntity::getStage, "ACTIVE")
                                    .eq(ReleaseRuntimeAckEntity::getStatus, "ACTIVE"));
            if (activeCount >= expected) activateSnapshot(release, release.getUpdatedBy());
        }
        release.setUpdatedAt(now);
        release.setRowVersion(release.getRowVersion() + 1L);
        releaseMapper.updateById(release);
        return toView(release);
    }

    @Transactional
    public ReleaseView rollback(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseId,
            String operatorId,
            String requestId,
            String traceId) {
        ConfigReleaseEntity release =
                requireRelease(tenantId, workspaceId, appId, environmentId, releaseId);
        if (!List.of("ACTIVE", "FAILED").contains(release.getReleaseStatus())) {
            throw new IllegalStateException(
                    "release cannot roll back from status: " + release.getReleaseStatus());
        }
        if (release.getRollbackReleaseId() != null) {
            return toView(requireReleaseById(release.getRollbackReleaseId()));
        }
        ConfigReleaseEntity rollback =
                createRollbackRelease(release, operatorId, requestId, traceId, LocalDateTime.now());
        return toView(rollback);
    }

    @Transactional
    public int reconcileTimedOutReleases(String tenantId, LocalDateTime now, int batchSize) {
        require(tenantId, "tenantId");
        List<ConfigReleaseEntity> timedOut =
                releaseMapper.selectList(
                        new LambdaQueryWrapper<ConfigReleaseEntity>()
                                .eq(ConfigReleaseEntity::getTenantId, tenantId)
                                .eq(ConfigReleaseEntity::getReleaseStatus, "DEPLOYING")
                                .eq(ConfigReleaseEntity::getRowStatus, "ACTIVE")
                                .isNotNull(ConfigReleaseEntity::getAckDeadlineAt)
                                .le(ConfigReleaseEntity::getAckDeadlineAt, now)
                                .orderByAsc(ConfigReleaseEntity::getAckDeadlineAt)
                                .last("LIMIT " + bounded(batchSize, 1, 500)));
        int reconciled = 0;
        for (ConfigReleaseEntity release : timedOut) {
            long rowVersion = release.getRowVersion() == null ? 1L : release.getRowVersion();
            int claimed =
                    releaseMapper.update(
                            null,
                            new LambdaUpdateWrapper<ConfigReleaseEntity>()
                                    .eq(ConfigReleaseEntity::getReleaseId, release.getReleaseId())
                                    .eq(ConfigReleaseEntity::getTenantId, tenantId)
                                    .eq(ConfigReleaseEntity::getReleaseStatus, "DEPLOYING")
                                    .eq(ConfigReleaseEntity::getRowVersion, rowVersion)
                                    .le(ConfigReleaseEntity::getAckDeadlineAt, now)
                                    .set(ConfigReleaseEntity::getAckDeadlineAt, null)
                                    .set(ConfigReleaseEntity::getUpdatedAt, now)
                                    .set(ConfigReleaseEntity::getUpdatedBy, "release-reconciler")
                                    .set(ConfigReleaseEntity::getRowVersion, rowVersion + 1));
            if (claimed != 1) continue;
            release.setRowVersion(rowVersion + 1);
            release.setAckDeadlineAt(null);
            release.setUpdatedBy("release-reconciler");
            handleAttemptFailure(
                    release,
                    "ACK_TIMEOUT",
                    "runtime acknowledgement deadline exceeded",
                    "release-timeout:" + release.getReleaseId(),
                    release.getTraceId(),
                    now);
            release.setUpdatedAt(now);
            release.setRowVersion(release.getRowVersion() + 1L);
            releaseMapper.updateById(release);
            reconciled++;
        }
        return reconciled;
    }

    @Transactional(readOnly = true)
    public List<ReleaseView> listReleases(
            String tenantId, String workspaceId, String appId, String environmentId) {
        validateScope(tenantId, workspaceId, appId, environmentId);
        return releaseMapper
                .selectList(
                        new LambdaQueryWrapper<ConfigReleaseEntity>()
                                .eq(ConfigReleaseEntity::getTenantId, tenantId)
                                .eq(ConfigReleaseEntity::getWorkspaceId, workspaceId)
                                .eq(ConfigReleaseEntity::getAppId, appId)
                                .eq(ConfigReleaseEntity::getEnvironmentId, environmentId)
                                .eq(ConfigReleaseEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(ConfigReleaseEntity::getCreatedAt))
                .stream()
                .map(ReleaseApplicationService::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RuntimeAckView> listRuntimeAcks(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseId) {
        requireRelease(tenantId, workspaceId, appId, environmentId, releaseId);
        return ackMapper
                .selectList(
                        new LambdaQueryWrapper<ReleaseRuntimeAckEntity>()
                                .eq(ReleaseRuntimeAckEntity::getReleaseId, releaseId)
                                .eq(ReleaseRuntimeAckEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(ReleaseRuntimeAckEntity::getInstanceId)
                                .orderByAsc(ReleaseRuntimeAckEntity::getStage))
                .stream()
                .map(ReleaseApplicationService::toAckView)
                .toList();
    }

    @Transactional(readOnly = true)
    public SnapshotView getSnapshot(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseId) {
        ConfigReleaseEntity release =
                requireRelease(tenantId, workspaceId, appId, environmentId, releaseId);
        return toView(requireSnapshot(release.getTargetRuntimeSnapshotId()));
    }

    private void activateSnapshot(ConfigReleaseEntity release, String operatorId) {
        RuntimeSnapshotEntity previous =
                snapshotMapper.selectOne(
                        new LambdaQueryWrapper<RuntimeSnapshotEntity>()
                                .eq(RuntimeSnapshotEntity::getTenantId, release.getTenantId())
                                .eq(RuntimeSnapshotEntity::getAppId, release.getAppId())
                                .eq(
                                        RuntimeSnapshotEntity::getEnvironmentId,
                                        release.getEnvironmentId())
                                .eq(RuntimeSnapshotEntity::getSnapshotStatus, "ACTIVE")
                                .eq(RuntimeSnapshotEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (previous != null) {
            previous.setSnapshotStatus("DEPRECATED");
            previous.setDeactivatedAt(LocalDateTime.now());
            snapshotMapper.updateById(previous);
        }
        RuntimeSnapshotEntity target = requireSnapshot(release.getTargetRuntimeSnapshotId());
        target.setSnapshotStatus("ACTIVE");
        target.setActivatedAt(LocalDateTime.now());
        target.setUpdatedBy(operatorId);
        snapshotMapper.updateById(target);
        release.setAckDeadlineAt(null);
        release.setFailureCode(null);
        release.setFailureMessage(null);
        if ("ROLLBACK".equals(release.getReleaseType())) {
            release.setReleaseStatus("ROLLED_BACK");
            if (release.getRollbackOfReleaseId() != null) {
                ConfigReleaseEntity original = requireReleaseById(release.getRollbackOfReleaseId());
                original.setReleaseStatus("ROLLED_BACK");
                original.setAckDeadlineAt(null);
                original.setUpdatedAt(LocalDateTime.now());
                original.setUpdatedBy(operatorId);
                original.setRowVersion(original.getRowVersion() + 1L);
                releaseMapper.updateById(original);
            }
        } else {
            release.setReleaseStatus("ACTIVE");
        }
    }

    private void enqueueActivateCommand(
            ConfigReleaseEntity release, String requestId, String traceId) {
        RuntimeSnapshotEntity snapshot = requireSnapshot(release.getTargetRuntimeSnapshotId());
        String eventType =
                "ROLLBACK".equals(release.getReleaseType())
                        ? "CONFIG_ROLLBACK_REQUESTED"
                        : "CONFIG_ACTIVATE_REQUESTED";
        String eventKey = release.getReleaseId() + ":" + eventType + ":1";
        if (outboxEventMapper.selectOne(
                        new LambdaQueryWrapper<OutboxEventEntity>()
                                .eq(OutboxEventEntity::getEventKey, eventKey)
                                .last("LIMIT 1"))
                != null) return;
        release.setDeploymentStage(
                "ROLLBACK".equals(release.getReleaseType()) ? "ROLLBACK" : "ACTIVATE");
        release.setDeploymentAttemptCount(1);
        release.setAckDeadlineAt(LocalDateTime.now().plusSeconds(ackTimeoutSeconds(release)));
        enqueueRuntimeCommand(
                release, snapshot, eventType, 1, release.getUpdatedBy(), requestId, traceId);
    }

    private void handleAttemptFailure(
            ConfigReleaseEntity release,
            String failureCode,
            String failureMessage,
            String requestId,
            String traceId,
            LocalDateTime now) {
        int attempts = value(release.getDeploymentAttemptCount(), 1);
        int maxAttempts = value(release.getMaxDeploymentAttempts(), defaultMaxDeploymentAttempts);
        release.setFailureCode(failureCode);
        release.setFailureMessage(truncate(failureMessage, 255));
        if (attempts < maxAttempts) {
            int nextAttempt = attempts + 1;
            String eventType = eventTypeForStage(release.getDeploymentStage());
            release.setDeploymentAttemptCount(nextAttempt);
            release.setAckDeadlineAt(
                    now.plusSeconds(ackTimeoutSeconds(release) + retryBackoffSeconds(nextAttempt)));
            enqueueRuntimeCommand(
                    release,
                    requireSnapshot(release.getTargetRuntimeSnapshotId()),
                    eventType,
                    nextAttempt,
                    release.getUpdatedBy(),
                    requestId,
                    traceId);
            return;
        }
        release.setReleaseStatus("FAILED");
        release.setAckDeadlineAt(null);
        if (Boolean.TRUE.equals(release.getAutoRollback())
                && release.getSourceRuntimeSnapshotId() != null
                && release.getRollbackReleaseId() == null) {
            createRollbackRelease(release, "release-reconciler", requestId, traceId, now);
        }
    }

    private ConfigReleaseEntity createRollbackRelease(
            ConfigReleaseEntity original,
            String operatorId,
            String requestId,
            String traceId,
            LocalDateTime now) {
        if (original.getSourceRuntimeSnapshotId() == null) {
            throw new IllegalStateException(
                    "release has no stable source snapshot to roll back to");
        }
        RuntimeSnapshotEntity stable = requireSnapshot(original.getSourceRuntimeSnapshotId());
        ConfigReleaseEntity rollback = new ConfigReleaseEntity();
        rollback.setReleaseId(RiskIds.releaseId());
        rollback.setReleaseNo(rollback.getReleaseId());
        rollback.setTenantId(original.getTenantId());
        rollback.setWorkspaceId(original.getWorkspaceId());
        rollback.setAppId(original.getAppId());
        rollback.setEnvironmentId(original.getEnvironmentId());
        rollback.setRuleSetId(original.getRuleSetId());
        rollback.setReleaseType("ROLLBACK");
        rollback.setReleaseStatus("DEPLOYING");
        rollback.setSourceRuntimeSnapshotId(original.getTargetRuntimeSnapshotId());
        rollback.setTargetRuntimeSnapshotId(stable.getSnapshotId());
        rollback.setRolloutPlanJson(original.getRolloutPlanJson());
        rollback.setApproveChannel("AUTO_ROLLBACK");
        rollback.setReleaseNote("Rollback release " + original.getReleaseId());
        rollback.setDeploymentStage("PREPARE");
        rollback.setDeploymentAttemptCount(1);
        rollback.setMaxDeploymentAttempts(
                value(original.getMaxDeploymentAttempts(), defaultMaxDeploymentAttempts));
        rollback.setAckTimeoutSeconds(ackTimeoutSeconds(original));
        rollback.setAckDeadlineAt(now.plusSeconds(ackTimeoutSeconds(rollback)));
        rollback.setAutoRollback(false);
        rollback.setRollbackOfReleaseId(original.getReleaseId());
        rollback.setRowStatus("ACTIVE");
        rollback.setCreatedAt(now);
        rollback.setCreatedBy(operatorId);
        rollback.setUpdatedAt(now);
        rollback.setUpdatedBy(operatorId);
        rollback.setRowVersion(1L);
        rollback.setRequestId(requestId);
        rollback.setTraceId(traceId);
        releaseMapper.insert(rollback);

        original.setRollbackReleaseId(rollback.getReleaseId());
        original.setReleaseStatus("FAILED");
        original.setAckDeadlineAt(null);
        original.setUpdatedAt(now);
        original.setUpdatedBy(operatorId);
        original.setRowVersion(original.getRowVersion() + 1L);
        releaseMapper.updateById(original);

        enqueueRuntimeCommand(
                rollback, stable, "CONFIG_PREPARE_REQUESTED", 1, operatorId, requestId, traceId);
        return rollback;
    }

    private void enqueueRuntimeCommand(
            ConfigReleaseEntity release,
            RuntimeSnapshotEntity snapshot,
            String eventType,
            int attempt,
            String operatorId,
            String requestId,
            String traceId) {
        String eventKey = release.getReleaseId() + ":" + eventType + ":" + attempt;
        if (outboxEventMapper.selectOne(
                        new LambdaQueryWrapper<OutboxEventEntity>()
                                .eq(OutboxEventEntity::getEventKey, eventKey)
                                .last("LIMIT 1"))
                != null) return;
        RuntimeSnapshotContentEntity content = contentMapper.selectById(snapshot.getSnapshotId());
        if (content == null) {
            throw new IllegalStateException(
                    "runtime snapshot content not found: " + snapshot.getSnapshotId());
        }
        OutboxEventEntity event = new OutboxEventEntity();
        event.setOutboxId(RiskIds.outboxId());
        event.setTenantId(release.getTenantId());
        event.setAppId(release.getAppId());
        event.setEnvironmentId(release.getEnvironmentId());
        event.setAggregateType("CONFIG_RELEASE");
        event.setAggregateId(release.getReleaseId());
        event.setEventType(eventType);
        event.setEventKey(eventKey);
        event.setEventPayloadJson(
                writeJson(
                        Map.of(
                                "eventType", eventType,
                                "releaseId", release.getReleaseId(),
                                "releaseType", release.getReleaseType(),
                                "deploymentAttempt", attempt,
                                "snapshotId", snapshot.getSnapshotId(),
                                "snapshotVersion", snapshot.getSnapshotVersion(),
                                "contentUri", snapshot.getContentUri(),
                                "contentSha256", snapshot.getContentSha256(),
                                "contentJson", content.getContentJson(),
                                "scope",
                                        Map.of(
                                                "tenantId",
                                                release.getTenantId(),
                                                "workspaceId",
                                                release.getWorkspaceId(),
                                                "appId",
                                                release.getAppId(),
                                                "environmentId",
                                                release.getEnvironmentId()))));
        event.setStatus("READY");
        event.setSendCount(0);
        event.setMaxSendCount(10);
        event.setNextSendAt(LocalDateTime.now());
        event.setCreatedAt(LocalDateTime.now());
        event.setCreatedBy(operatorId);
        event.setUpdatedAt(event.getCreatedAt());
        event.setUpdatedBy(operatorId);
        event.setRowVersion(1L);
        event.setRequestId(requestId);
        event.setTraceId(traceId);
        outboxEventMapper.insert(event);
    }

    private RuntimeSnapshotEntity findActiveSnapshot(ConfigReleaseEntity release) {
        return snapshotMapper.selectOne(
                new LambdaQueryWrapper<RuntimeSnapshotEntity>()
                        .eq(RuntimeSnapshotEntity::getTenantId, release.getTenantId())
                        .eq(RuntimeSnapshotEntity::getWorkspaceId, release.getWorkspaceId())
                        .eq(RuntimeSnapshotEntity::getAppId, release.getAppId())
                        .eq(RuntimeSnapshotEntity::getEnvironmentId, release.getEnvironmentId())
                        .eq(RuntimeSnapshotEntity::getSnapshotStatus, "ACTIVE")
                        .eq(RuntimeSnapshotEntity::getRowStatus, "ACTIVE")
                        .last("LIMIT 1"));
    }

    private static String eventTypeForStage(String stage) {
        return switch (stage == null ? "PREPARE" : stage) {
            case "PREPARE" -> "CONFIG_PREPARE_REQUESTED";
            case "ACTIVATE" -> "CONFIG_ACTIVATE_REQUESTED";
            case "ROLLBACK" -> "CONFIG_ROLLBACK_REQUESTED";
            default -> throw new IllegalStateException("unsupported deployment stage: " + stage);
        };
    }

    private static String normalizeAckStage(String stage) {
        return switch (stage.trim().toUpperCase()) {
            case "PREPARE", "READY" -> "READY";
            case "ACTIVATE", "ROLLBACK", "ACTIVE" -> "ACTIVE";
            default -> throw new IllegalArgumentException("ACK stage is invalid");
        };
    }

    private int ackTimeoutSeconds(ConfigReleaseEntity release) {
        return value(release.getAckTimeoutSeconds(), defaultAckTimeoutSeconds);
    }

    private static long retryBackoffSeconds(int attempt) {
        return Math.min(30L, 1L << Math.min(attempt - 1, 5));
    }

    private int expectedRuntimeCount(String rolloutPlanJson) {
        if (rolloutPlanJson == null) return 1;
        try {
            return Math.max(
                    1,
                    objectMapper.readTree(rolloutPlanJson).path("expectedRuntimeCount").asInt(1));
        } catch (JsonProcessingException ignored) {
            return 1;
        }
    }

    private String operator(ConfigReleaseEntity release) {
        return release.getUpdatedBy();
    }

    private long nextSnapshotVersion(
            String tenantId, String workspaceId, String appId, String environmentId) {
        RuntimeSnapshotEntity latest =
                snapshotMapper.selectOne(
                        new LambdaQueryWrapper<RuntimeSnapshotEntity>()
                                .eq(RuntimeSnapshotEntity::getTenantId, tenantId)
                                .eq(RuntimeSnapshotEntity::getWorkspaceId, workspaceId)
                                .eq(RuntimeSnapshotEntity::getAppId, appId)
                                .eq(RuntimeSnapshotEntity::getEnvironmentId, environmentId)
                                .orderByDesc(RuntimeSnapshotEntity::getSnapshotVersion)
                                .last("LIMIT 1"));
        return latest == null || latest.getSnapshotVersion() == null
                ? 1L
                : latest.getSnapshotVersion() + 1L;
    }

    private void validateScope(
            String tenantId, String workspaceId, String appId, String environmentId) {
        workspaceService.get(tenantId, workspaceId);
        applicationService.get(tenantId, workspaceId, appId);
        environmentService.get(tenantId, workspaceId, appId, environmentId);
    }

    private RuleSetEntity requireRuleSet(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String ruleSetId) {
        validateScope(tenantId, workspaceId, appId, environmentId);
        RuleSetEntity set =
                ruleSetMapper.selectOne(
                        new LambdaQueryWrapper<RuleSetEntity>()
                                .eq(RuleSetEntity::getTenantId, tenantId)
                                .eq(RuleSetEntity::getWorkspaceId, workspaceId)
                                .eq(RuleSetEntity::getAppId, appId)
                                .eq(RuleSetEntity::getEnvironmentId, environmentId)
                                .eq(RuleSetEntity::getRuleSetId, ruleSetId)
                                .eq(RuleSetEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (set == null)
            throw new IllegalArgumentException("rule set not found in scope: " + ruleSetId);
        return set;
    }

    private ConfigReleaseEntity requireRelease(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseId) {
        validateScope(tenantId, workspaceId, appId, environmentId);
        ConfigReleaseEntity release =
                releaseMapper.selectOne(
                        new LambdaQueryWrapper<ConfigReleaseEntity>()
                                .eq(ConfigReleaseEntity::getTenantId, tenantId)
                                .eq(ConfigReleaseEntity::getWorkspaceId, workspaceId)
                                .eq(ConfigReleaseEntity::getAppId, appId)
                                .eq(ConfigReleaseEntity::getEnvironmentId, environmentId)
                                .eq(ConfigReleaseEntity::getReleaseId, releaseId)
                                .eq(ConfigReleaseEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (release == null)
            throw new IllegalArgumentException("release not found in scope: " + releaseId);
        return release;
    }

    private ConfigReleaseEntity requireReleaseById(String releaseId) {
        ConfigReleaseEntity release = releaseMapper.selectById(releaseId);
        if (release == null || !"ACTIVE".equals(release.getRowStatus())) {
            throw new IllegalArgumentException("release not found: " + releaseId);
        }
        return release;
    }

    private RuntimeSnapshotEntity requireSnapshot(String snapshotId) {
        RuntimeSnapshotEntity snapshot = snapshotMapper.selectById(snapshotId);
        if (snapshot == null)
            throw new IllegalArgumentException("runtime snapshot not found: " + snapshotId);
        return snapshot;
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("failed to serialize runtime snapshot", e);
        }
    }

    private List<String> readFeatureRefs(String value) {
        if (value == null || value.isBlank()) return List.of();
        try {
            return objectMapper.readValue(
                    value, new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {});
        } catch (JsonProcessingException invalidFeatureRefs) {
            throw new IllegalArgumentException(
                    "rule featureRefsJson is invalid", invalidFeatureRefs);
        }
    }

    private static String sha256(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte item : digest) result.append(String.format("%02x", item));
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static void require(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " must not be blank");
    }

    private static int bounded(int value, int min, int max) {
        if (value < min || value > max) {
            throw new IllegalArgumentException("value must be between " + min + " and " + max);
        }
        return value;
    }

    private static int value(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private static String truncate(String value, int maxLength) {
        if (value == null || value.isBlank()) return null;
        return value.substring(0, Math.min(value.length(), maxLength));
    }

    private static ReleaseView toView(ConfigReleaseEntity value) {
        return new ReleaseView(
                value.getReleaseId(),
                value.getReleaseNo(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getReleaseType(),
                value.getReleaseStatus(),
                value.getSourceRuntimeSnapshotId(),
                value.getTargetRuntimeSnapshotId(),
                value.getRolloutPlanJson(),
                value.getDeploymentStage(),
                value.getDeploymentAttemptCount(),
                value.getMaxDeploymentAttempts(),
                value.getAckTimeoutSeconds(),
                value.getAckDeadlineAt(),
                value.getAutoRollback(),
                value.getRollbackOfReleaseId(),
                value.getRollbackReleaseId(),
                value.getFailureCode(),
                value.getFailureMessage(),
                value.getCreatedAt(),
                value.getUpdatedAt());
    }

    private static SnapshotView toView(RuntimeSnapshotEntity value) {
        return new SnapshotView(
                value.getSnapshotId(),
                value.getReleaseId(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getSnapshotVersion(),
                value.getContentUri(),
                value.getContentSizeBytes(),
                value.getContentSha256(),
                value.getSnapshotStatus(),
                value.getMaxRuleCount(),
                value.getRuleSetCount(),
                value.getCompiledAt());
    }

    private static RuntimeAckView toAckView(ReleaseRuntimeAckEntity value) {
        return new RuntimeAckView(
                value.getAckId(),
                value.getReleaseId(),
                value.getRuntimeType(),
                value.getInstanceId(),
                value.getStage(),
                value.getStatus(),
                value.getRuntimeVersion(),
                value.getMessage(),
                value.getReceivedAt());
    }
}
