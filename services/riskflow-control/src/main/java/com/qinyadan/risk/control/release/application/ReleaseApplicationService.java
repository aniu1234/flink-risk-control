package com.qinyadan.risk.control.release.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
            ObjectMapper objectMapper) {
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
        release.setRolloutPlanJson("{\"expectedRuntimeCount\":" + expected + "}");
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
            item.put("versionNo", version.getVersionNo());
            item.put("dslLanguage", version.getDslLanguage());
            item.put("dslText", version.getDslText());
            item.put("compiledChecksum", version.getCompiledChecksum());
            item.put("featureRefs", readFeatureRefs(version.getFeatureRefsJson()));
            snapshotRules.add(item);
        }

        long snapshotVersion = nextSnapshotVersion(tenantId, appId, environmentId);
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
        snapshot.setSnapshotStatus("PUBLISHED");
        snapshot.setUpdatedAt(LocalDateTime.now());
        snapshot.setUpdatedBy(operatorId);
        snapshotMapper.updateById(snapshot);
        release.setReleaseStatus("DEPLOYING");
        release.setUpdatedAt(LocalDateTime.now());
        release.setUpdatedBy(operatorId);
        release.setRequestId(requestId);
        release.setTraceId(traceId);
        releaseMapper.updateById(release);
        OutboxEventEntity event = new OutboxEventEntity();
        event.setOutboxId(RiskIds.outboxId());
        event.setTenantId(tenantId);
        event.setAppId(appId);
        event.setEnvironmentId(environmentId);
        event.setAggregateType("CONFIG_RELEASE");
        event.setAggregateId(releaseId);
        event.setEventType("CONFIG_PREPARE_REQUESTED");
        event.setEventKey(releaseId + ":PREPARE:" + snapshot.getSnapshotId());
        event.setEventPayloadJson(
                writeJson(
                        Map.of(
                                "eventType", "CONFIG_PREPARE_REQUESTED",
                                "releaseId", releaseId,
                                "snapshotId", snapshot.getSnapshotId(),
                                "snapshotVersion", snapshot.getSnapshotVersion(),
                                "contentUri", snapshot.getContentUri(),
                                "contentSha256", snapshot.getContentSha256(),
                                "contentJson",
                                        contentMapper
                                                .selectById(snapshot.getSnapshotId())
                                                .getContentJson(),
                                "scope",
                                        Map.of(
                                                "tenantId",
                                                tenantId,
                                                "workspaceId",
                                                workspaceId,
                                                "appId",
                                                appId,
                                                "environmentId",
                                                environmentId))));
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
        if (!"DEPLOYING".equals(release.getReleaseStatus())) {
            throw new IllegalStateException("release is not waiting for runtime acknowledgement");
        }
        require(request == null ? null : request.runtimeType(), "runtimeType");
        require(request == null ? null : request.instanceId(), "instanceId");
        require(request == null ? null : request.stage(), "stage");
        require(request == null ? null : request.status(), "status");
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
                                .eq(ReleaseRuntimeAckEntity::getStage, request.stage())
                                .last("LIMIT 1"));
        LocalDateTime now = LocalDateTime.now();
        if (ack == null) {
            ack = new ReleaseRuntimeAckEntity();
            ack.setAckId(RiskIds.releaseAckId());
            ack.setReleaseId(releaseId);
            ack.setTenantId(tenantId);
            ack.setRuntimeType(request.runtimeType());
            ack.setInstanceId(request.instanceId());
            ack.setStage(request.stage());
            ack.setCreatedAt(now);
            ack.setCreatedBy(request.instanceId());
            ack.setRowVersion(1L);
            ack.setRowStatus("ACTIVE");
        }
        ack.setStatus(request.status());
        ack.setRuntimeVersion(request.runtimeVersion());
        ack.setMessage(request.message());
        ack.setReceivedAt(now);
        ack.setUpdatedAt(now);
        ack.setUpdatedBy(request.instanceId());
        ack.setRequestId(requestId);
        ack.setTraceId(traceId);
        if (ack.getCreatedAt().equals(now)) ackMapper.insert(ack);
        else ackMapper.updateById(ack);

        if ("FAILED".equalsIgnoreCase(request.status())) {
            release.setReleaseStatus("FAILED");
        } else if ("READY".equalsIgnoreCase(request.status())
                && "READY".equalsIgnoreCase(request.stage())) {
            int expected = expectedRuntimeCount(release.getRolloutPlanJson());
            long readyCount =
                    ackMapper.selectCount(
                            new LambdaQueryWrapper<ReleaseRuntimeAckEntity>()
                                    .eq(ReleaseRuntimeAckEntity::getReleaseId, releaseId)
                                    .eq(ReleaseRuntimeAckEntity::getStage, "READY")
                                    .eq(ReleaseRuntimeAckEntity::getStatus, "READY"));
            if (readyCount >= expected) enqueueActivateCommand(release, requestId, traceId);
        } else if ("ACTIVE".equalsIgnoreCase(request.status())
                && "ACTIVE".equalsIgnoreCase(request.stage())) {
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
        requireRelease(tenantId, workspaceId, appId, environmentId, releaseId);
        return toView(requireSnapshotByRelease(releaseId));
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
        release.setReleaseStatus("ACTIVE");
    }

    private void enqueueActivateCommand(
            ConfigReleaseEntity release, String requestId, String traceId) {
        RuntimeSnapshotEntity snapshot = requireSnapshot(release.getTargetRuntimeSnapshotId());
        RuntimeSnapshotContentEntity content = contentMapper.selectById(snapshot.getSnapshotId());
        String eventKey = release.getReleaseId() + ":ACTIVATE:" + snapshot.getSnapshotId();
        if (outboxEventMapper.selectOne(
                        new LambdaQueryWrapper<OutboxEventEntity>()
                                .eq(OutboxEventEntity::getEventKey, eventKey)
                                .last("LIMIT 1"))
                != null) return;
        OutboxEventEntity event = new OutboxEventEntity();
        event.setOutboxId(RiskIds.outboxId());
        event.setTenantId(release.getTenantId());
        event.setAppId(release.getAppId());
        event.setEnvironmentId(release.getEnvironmentId());
        event.setAggregateType("CONFIG_RELEASE");
        event.setAggregateId(release.getReleaseId());
        event.setEventType("CONFIG_ACTIVATE_REQUESTED");
        event.setEventKey(eventKey);
        event.setEventPayloadJson(
                writeJson(
                        Map.of(
                                "eventType", "CONFIG_ACTIVATE_REQUESTED",
                                "releaseId", release.getReleaseId(),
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
        event.setCreatedBy(release.getUpdatedBy());
        event.setUpdatedAt(event.getCreatedAt());
        event.setUpdatedBy(release.getUpdatedBy());
        event.setRowVersion(1L);
        event.setRequestId(requestId);
        event.setTraceId(traceId);
        outboxEventMapper.insert(event);
    }

    private int expectedRuntimeCount(String rolloutPlanJson) {
        if (rolloutPlanJson == null) return 1;
        int start = rolloutPlanJson.indexOf("expectedRuntimeCount\":") + 21;
        int end = rolloutPlanJson.indexOf('}', start);
        if (start < 21 || end < 0) return 1;
        try {
            return Integer.parseInt(rolloutPlanJson.substring(start, end));
        } catch (NumberFormatException ignored) {
            return 1;
        }
    }

    private String operator(ConfigReleaseEntity release) {
        return release.getUpdatedBy();
    }

    private long nextSnapshotVersion(String tenantId, String appId, String environmentId) {
        RuntimeSnapshotEntity latest =
                snapshotMapper.selectOne(
                        new LambdaQueryWrapper<RuntimeSnapshotEntity>()
                                .eq(RuntimeSnapshotEntity::getTenantId, tenantId)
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

    private RuntimeSnapshotEntity requireSnapshot(String snapshotId) {
        RuntimeSnapshotEntity snapshot = snapshotMapper.selectById(snapshotId);
        if (snapshot == null)
            throw new IllegalArgumentException("runtime snapshot not found: " + snapshotId);
        return snapshot;
    }

    private RuntimeSnapshotEntity requireSnapshotByRelease(String releaseId) {
        RuntimeSnapshotEntity snapshot =
                snapshotMapper.selectOne(
                        new LambdaQueryWrapper<RuntimeSnapshotEntity>()
                                .eq(RuntimeSnapshotEntity::getReleaseId, releaseId)
                                .last("LIMIT 1"));
        if (snapshot == null)
            throw new IllegalArgumentException("runtime snapshot not found for release");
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
