package com.qinyadan.risk.control.experiment.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.qinyadan.risk.contracts.experiment.EvaluationFact;
import com.qinyadan.risk.control.audit.application.AuditCommand;
import com.qinyadan.risk.control.audit.application.AuditLogWriter;
import com.qinyadan.risk.control.experiment.api.ExperimentRequests.CreateDatasetRequest;
import com.qinyadan.risk.control.experiment.api.ExperimentRequests.CreateReplayRunRequest;
import com.qinyadan.risk.control.experiment.api.ExperimentRequests.RunSimulationRequest;
import com.qinyadan.risk.control.experiment.api.ExperimentViews.DatasetView;
import com.qinyadan.risk.control.experiment.api.ExperimentViews.RunView;
import com.qinyadan.risk.control.experiment.api.ExperimentViews.SimulationView;
import com.qinyadan.risk.control.experiment.domain.ExperimentRunStateMachine;
import com.qinyadan.risk.control.experiment.domain.ExperimentRunStatus;
import com.qinyadan.risk.control.experiment.domain.RuleSimulationEngine;
import com.qinyadan.risk.control.experiment.domain.RuleSimulationEngine.SimulationOutcome;
import com.qinyadan.risk.control.experiment.domain.RuleSimulationEngine.SimulationResult;
import com.qinyadan.risk.control.experiment.domain.RuleSimulationEngine.SimulationRule;
import com.qinyadan.risk.control.experiment.infrastructure.EvaluationDatasetEntity;
import com.qinyadan.risk.control.experiment.infrastructure.EvaluationDatasetMapper;
import com.qinyadan.risk.control.experiment.infrastructure.EvaluationFactEntity;
import com.qinyadan.risk.control.experiment.infrastructure.EvaluationFactMapper;
import com.qinyadan.risk.control.experiment.infrastructure.ExperimentRunEntity;
import com.qinyadan.risk.control.experiment.infrastructure.ExperimentRunMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleDefinitionMapper;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionEntity;
import com.qinyadan.risk.control.strategy.infrastructure.RuleVersionMapper;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ExperimentApplicationService {
    private static final Set<String> DATASET_SOURCES =
            Set.of("INLINE", "EVENT_INGEST", "OBJECT_STORAGE");
    private static final int MAX_RULE_VERSIONS = 100;

    private final EvaluationDatasetMapper datasetMapper;
    private final ExperimentRunMapper runMapper;
    private final EvaluationFactMapper factMapper;
    private final RuleVersionMapper ruleVersionMapper;
    private final RuleDefinitionMapper ruleDefinitionMapper;
    private final ExperimentSideEffectGuard sideEffectGuard;
    private final AuditLogWriter auditLogWriter;
    private final ObjectMapper objectMapper;
    private final RuleSimulationEngine simulationEngine = new RuleSimulationEngine();

    @Transactional
    public DatasetView createDataset(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            CreateDatasetRequest request,
            String requestId,
            String traceId) {
        TenantContext context = requireScope(tenantId, workspaceId, appId, environmentId);
        requireRequestId(requestId);
        auditLogWriter.requireNotProcessed(tenantId, "EXPERIMENT_DATASET_CREATE", requestId);
        require(request == null ? null : request.datasetName(), "datasetName");
        require(request.eventType(), "eventType");
        String sourceType = upper(request.sourceType(), "sourceType");
        if (!DATASET_SOURCES.contains(sourceType)) {
            throw new IllegalArgumentException("sourceType is invalid");
        }
        if (request.sampleCount() < 1 || request.sampleCount() > 10_000_000L) {
            throw new IllegalArgumentException("sampleCount must be between 1 and 10000000");
        }
        if (request.eventTimeFrom() != null
                && request.eventTimeTo() != null
                && request.eventTimeFrom() >= request.eventTimeTo()) {
            throw new IllegalArgumentException("eventTimeFrom must be before eventTimeTo");
        }
        if ("OBJECT_STORAGE".equals(sourceType)) {
            require(request.contentUri(), "contentUri");
            require(request.contentSha256(), "contentSha256");
        }

        LocalDateTime now = LocalDateTime.now();
        EvaluationDatasetEntity entity = new EvaluationDatasetEntity();
        entity.setDatasetId(RiskIds.evaluationDatasetId());
        entity.setTenantId(tenantId);
        entity.setWorkspaceId(workspaceId);
        entity.setAppId(appId);
        entity.setEnvironmentId(environmentId);
        entity.setDatasetName(request.datasetName().trim());
        entity.setEventType(request.eventType().trim().toUpperCase());
        entity.setSourceType(sourceType);
        entity.setFilterJson(toJson(request.filter() == null ? Map.of() : request.filter()));
        entity.setSampleCount(request.sampleCount());
        entity.setEventTimeFrom(fromEpochMillis(request.eventTimeFrom()));
        entity.setEventTimeTo(fromEpochMillis(request.eventTimeTo()));
        entity.setFeatureSnapshotVersion(request.featureSnapshotVersion());
        entity.setLabelCutoffAt(fromEpochMillis(request.labelCutoffAt()));
        entity.setContentUri(request.contentUri());
        entity.setContentSha256(request.contentSha256());
        entity.setStatus("READY");
        entity.setSideEffectMode("SUPPRESSED");
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(now);
        entity.setCreatedBy(context.getSubjectId());
        entity.setUpdatedAt(now);
        entity.setUpdatedBy(context.getSubjectId());
        entity.setRowVersion(1L);
        entity.setRequestId(requestId);
        entity.setTraceId(traceId);
        datasetMapper.insert(entity);
        auditLogWriter.recordSuccess(
                audit(
                        context,
                        "EVALUATION_DATASET",
                        entity.getDatasetId(),
                        "EXPERIMENT_DATASET_CREATE",
                        requestId,
                        traceId));
        return toView(entity);
    }

    public List<DatasetView> listDatasets(
            String tenantId, String workspaceId, String appId, String environmentId) {
        requireScope(tenantId, workspaceId, appId, environmentId);
        return datasetMapper
                .selectList(
                        new LambdaQueryWrapper<EvaluationDatasetEntity>()
                                .eq(EvaluationDatasetEntity::getTenantId, tenantId)
                                .eq(EvaluationDatasetEntity::getWorkspaceId, workspaceId)
                                .eq(EvaluationDatasetEntity::getAppId, appId)
                                .eq(EvaluationDatasetEntity::getEnvironmentId, environmentId)
                                .eq(EvaluationDatasetEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(EvaluationDatasetEntity::getCreatedAt))
                .stream()
                .map(ExperimentApplicationService::toView)
                .toList();
    }

    @Transactional
    public SimulationView simulate(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            RunSimulationRequest request,
            String requestId,
            String traceId) {
        TenantContext context = requireScope(tenantId, workspaceId, appId, environmentId);
        requireRequestId(requestId);
        auditLogWriter.requireNotProcessed(tenantId, "EXPERIMENT_SIMULATE", requestId);
        require(request == null ? null : request.runName(), "runName");
        require(request.datasetId(), "datasetId");
        require(request.sampleId(), "sampleId");
        require(request.runtimeProfileVersion(), "runtimeProfileVersion");
        validateRuleVersionIds(request.ruleVersionIds());
        sideEffectGuard.requireSuppressed();
        EvaluationDatasetEntity dataset =
                requireDataset(tenantId, workspaceId, appId, environmentId, request.datasetId());
        List<SimulationRule> rules =
                loadRules(tenantId, workspaceId, appId, environmentId, request.ruleVersionIds());

        LocalDateTime now = LocalDateTime.now();
        ExperimentRunEntity run =
                newRun(context, dataset, request.runName(), "SIMULATION", requestId, traceId);
        run.setRuntimeProfileVersion(request.runtimeProfileVersion().trim());
        run.setCandidateRuleVersionsJson(toJson(request.ruleVersionIds()));
        run.setStatus(ExperimentRunStatus.CREATED.name());
        run.setSampleCount(1L);
        runMapper.insert(run);
        transition(run, ExperimentRunStatus.RUNNING);
        run.setStartedAt(now);
        runMapper.updateById(run);

        String inputChecksum = checksum(request.input() == null ? Map.of() : request.input());
        SimulationResult result = simulationEngine.evaluate(rules, request.input());
        List<EvaluationFact> facts =
                result.outcomes().stream()
                        .map(
                                outcome ->
                                        persistFact(
                                                context,
                                                run,
                                                request.sampleId(),
                                                outcome,
                                                inputChecksum,
                                                traceId))
                        .toList();

        run.setProcessedCount(1L);
        run.setMatchedCount(result.outcomes().stream().filter(SimulationOutcome::matched).count());
        run.setErrorCount(
                result.outcomes().stream().filter(value -> "ERROR".equals(value.status())).count());
        transition(
                run,
                result.hasErrors() ? ExperimentRunStatus.PARTIAL : ExperimentRunStatus.SUCCEEDED);
        run.setFinishedAt(LocalDateTime.now());
        runMapper.updateById(run);
        auditLogWriter.recordSuccess(
                audit(
                        context,
                        "EXPERIMENT_RUN",
                        run.getExperimentRunId(),
                        "EXPERIMENT_SIMULATE",
                        requestId,
                        traceId));
        return new SimulationView(
                toView(run), result.riskLevel(), result.riskScore(), result.action(), facts);
    }

    @Transactional
    public RunView createReplayRun(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            CreateReplayRunRequest request,
            String requestId,
            String traceId) {
        TenantContext context = requireScope(tenantId, workspaceId, appId, environmentId);
        requireRequestId(requestId);
        auditLogWriter.requireNotProcessed(tenantId, "EXPERIMENT_REPLAY_CREATE", requestId);
        require(request == null ? null : request.runName(), "runName");
        require(request.datasetId(), "datasetId");
        require(request.runtimeProfileVersion(), "runtimeProfileVersion");
        validateRuleVersionIds(request.ruleVersionIds());
        sideEffectGuard.requireSuppressed();
        EvaluationDatasetEntity dataset =
                requireDataset(tenantId, workspaceId, appId, environmentId, request.datasetId());
        if ("INLINE".equals(dataset.getSourceType())) {
            throw new IllegalArgumentException(
                    "INLINE dataset cannot create a historical replay run");
        }
        loadRules(tenantId, workspaceId, appId, environmentId, request.ruleVersionIds());

        ExperimentRunEntity run =
                newRun(
                        context,
                        dataset,
                        request.runName(),
                        "HISTORICAL_REPLAY",
                        requestId,
                        traceId);
        run.setRuntimeProfileVersion(request.runtimeProfileVersion().trim());
        run.setCandidateRuleVersionsJson(toJson(request.ruleVersionIds()));
        run.setStatus(ExperimentRunStatus.CREATED.name());
        run.setSampleCount(dataset.getSampleCount());
        runMapper.insert(run);
        transition(run, ExperimentRunStatus.QUEUED);
        runMapper.updateById(run);
        auditLogWriter.recordSuccess(
                audit(
                        context,
                        "EXPERIMENT_RUN",
                        run.getExperimentRunId(),
                        "EXPERIMENT_REPLAY_CREATE",
                        requestId,
                        traceId));
        return toView(run);
    }

    public List<RunView> listRuns(
            String tenantId, String workspaceId, String appId, String environmentId) {
        requireScope(tenantId, workspaceId, appId, environmentId);
        return runMapper
                .selectList(
                        new LambdaQueryWrapper<ExperimentRunEntity>()
                                .eq(ExperimentRunEntity::getTenantId, tenantId)
                                .eq(ExperimentRunEntity::getWorkspaceId, workspaceId)
                                .eq(ExperimentRunEntity::getAppId, appId)
                                .eq(ExperimentRunEntity::getEnvironmentId, environmentId)
                                .eq(ExperimentRunEntity::getRowStatus, "ACTIVE")
                                .orderByDesc(ExperimentRunEntity::getCreatedAt))
                .stream()
                .map(ExperimentApplicationService::toView)
                .toList();
    }

    public List<EvaluationFact> listFacts(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String experimentRunId) {
        requireScope(tenantId, workspaceId, appId, environmentId);
        requireRun(tenantId, workspaceId, appId, environmentId, experimentRunId);
        return factMapper
                .selectList(
                        new LambdaQueryWrapper<EvaluationFactEntity>()
                                .eq(EvaluationFactEntity::getTenantId, tenantId)
                                .eq(EvaluationFactEntity::getWorkspaceId, workspaceId)
                                .eq(EvaluationFactEntity::getAppId, appId)
                                .eq(EvaluationFactEntity::getEnvironmentId, environmentId)
                                .eq(EvaluationFactEntity::getExperimentRunId, experimentRunId)
                                .eq(EvaluationFactEntity::getRowStatus, "ACTIVE")
                                .orderByAsc(EvaluationFactEntity::getCreatedAt))
                .stream()
                .map(ExperimentApplicationService::toContract)
                .toList();
    }

    private List<SimulationRule> loadRules(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            List<String> ruleVersionIds) {
        return ruleVersionIds.stream()
                .map(
                        ruleVersionId -> {
                            RuleVersionEntity version =
                                    ruleVersionMapper.selectOne(
                                            new LambdaQueryWrapper<RuleVersionEntity>()
                                                    .eq(RuleVersionEntity::getTenantId, tenantId)
                                                    .eq(
                                                            RuleVersionEntity::getWorkspaceId,
                                                            workspaceId)
                                                    .eq(RuleVersionEntity::getAppId, appId)
                                                    .eq(
                                                            RuleVersionEntity::getEnvironmentId,
                                                            environmentId)
                                                    .eq(
                                                            RuleVersionEntity::getRuleVersionId,
                                                            ruleVersionId)
                                                    .eq(RuleVersionEntity::getRowStatus, "ACTIVE")
                                                    .last("LIMIT 1"));
                            if (version == null) {
                                throw new IllegalArgumentException(
                                        "ruleVersionId does not exist in trusted scope");
                            }
                            if (!"AVIATOR".equalsIgnoreCase(version.getDslLanguage())) {
                                throw new IllegalArgumentException(
                                        "only AVIATOR rule versions can be simulated");
                            }
                            RuleDefinitionEntity rule =
                                    ruleDefinitionMapper.selectOne(
                                            new LambdaQueryWrapper<RuleDefinitionEntity>()
                                                    .eq(RuleDefinitionEntity::getTenantId, tenantId)
                                                    .eq(
                                                            RuleDefinitionEntity::getWorkspaceId,
                                                            workspaceId)
                                                    .eq(RuleDefinitionEntity::getAppId, appId)
                                                    .eq(
                                                            RuleDefinitionEntity::getEnvironmentId,
                                                            environmentId)
                                                    .eq(
                                                            RuleDefinitionEntity::getRuleId,
                                                            version.getRuleId())
                                                    .eq(
                                                            RuleDefinitionEntity::getRowStatus,
                                                            "ACTIVE")
                                                    .last("LIMIT 1"));
                            if (rule == null) {
                                throw new IllegalArgumentException(
                                        "rule definition does not exist in trusted scope");
                            }
                            return new SimulationRule(
                                    version.getRuleVersionId(),
                                    rule.getRuleId(),
                                    version.getDslText(),
                                    rule.getRiskLevel(),
                                    rule.getRiskScoreWeight() == null
                                            ? 50
                                            : rule.getRiskScoreWeight(),
                                    rule.getActionRecommendation());
                        })
                .toList();
    }

    private EvaluationFact persistFact(
            TenantContext context,
            ExperimentRunEntity run,
            String sampleId,
            SimulationOutcome outcome,
            String inputChecksum,
            String traceId) {
        LocalDateTime now = LocalDateTime.now();
        EvaluationFactEntity entity = new EvaluationFactEntity();
        entity.setEvaluationFactId(RiskIds.evaluationFactId());
        entity.setExperimentRunId(run.getExperimentRunId());
        entity.setDatasetId(run.getDatasetId());
        entity.setTenantId(context.getTenantId());
        entity.setWorkspaceId(context.getWorkspaceId());
        entity.setAppId(context.getAppId());
        entity.setEnvironmentId(context.getEnvironment());
        entity.setSourceEventId(sampleId.trim());
        entity.setRuleVersionId(outcome.ruleVersionId());
        entity.setRuleId(outcome.ruleId());
        entity.setEvaluationStatus(outcome.status());
        entity.setMatched(outcome.matched());
        entity.setRiskLevel(outcome.riskLevel());
        entity.setRiskScore(outcome.riskScore());
        entity.setAction(outcome.action());
        entity.setDurationMicros(outcome.durationMicros());
        entity.setInputChecksum(inputChecksum);
        entity.setExplanationJson(
                toJson(
                        Map.of(
                                "status",
                                outcome.status(),
                                "matched",
                                outcome.matched(),
                                "errorCode",
                                outcome.errorCode() == null ? "" : outcome.errorCode())));
        entity.setSideEffectMode("SUPPRESSED");
        entity.setEvaluatedAt(now);
        entity.setRowStatus("ACTIVE");
        entity.setCreatedAt(now);
        entity.setCreatedBy(context.getSubjectId());
        entity.setTraceId(traceId);
        factMapper.insert(entity);
        return toContract(entity);
    }

    private ExperimentRunEntity newRun(
            TenantContext context,
            EvaluationDatasetEntity dataset,
            String runName,
            String mode,
            String requestId,
            String traceId) {
        LocalDateTime now = LocalDateTime.now();
        ExperimentRunEntity run = new ExperimentRunEntity();
        run.setExperimentRunId(RiskIds.experimentRunId());
        run.setDatasetId(dataset.getDatasetId());
        run.setTenantId(context.getTenantId());
        run.setWorkspaceId(context.getWorkspaceId());
        run.setAppId(context.getAppId());
        run.setEnvironmentId(context.getEnvironment());
        run.setRunName(runName.trim());
        run.setRunMode(mode);
        run.setSideEffectMode("SUPPRESSED");
        run.setProcessedCount(0L);
        run.setMatchedCount(0L);
        run.setErrorCount(0L);
        run.setRowStatus("ACTIVE");
        run.setCreatedAt(now);
        run.setCreatedBy(context.getSubjectId());
        run.setUpdatedAt(now);
        run.setUpdatedBy(context.getSubjectId());
        run.setRowVersion(1L);
        run.setRequestId(requestId);
        run.setTraceId(traceId);
        return run;
    }

    private void transition(ExperimentRunEntity run, ExperimentRunStatus target) {
        ExperimentRunStatus current = ExperimentRunStatus.valueOf(run.getStatus());
        run.setStatus(ExperimentRunStateMachine.transition(current, target).name());
        run.setUpdatedAt(LocalDateTime.now());
        run.setRowVersion(run.getRowVersion() + 1L);
    }

    private EvaluationDatasetEntity requireDataset(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String datasetId) {
        EvaluationDatasetEntity value =
                datasetMapper.selectOne(
                        new LambdaQueryWrapper<EvaluationDatasetEntity>()
                                .eq(EvaluationDatasetEntity::getTenantId, tenantId)
                                .eq(EvaluationDatasetEntity::getWorkspaceId, workspaceId)
                                .eq(EvaluationDatasetEntity::getAppId, appId)
                                .eq(EvaluationDatasetEntity::getEnvironmentId, environmentId)
                                .eq(EvaluationDatasetEntity::getDatasetId, datasetId)
                                .eq(EvaluationDatasetEntity::getStatus, "READY")
                                .eq(EvaluationDatasetEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (value == null) {
            throw new IllegalArgumentException("dataset does not exist or is not ready");
        }
        return value;
    }

    private ExperimentRunEntity requireRun(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String experimentRunId) {
        ExperimentRunEntity value =
                runMapper.selectOne(
                        new LambdaQueryWrapper<ExperimentRunEntity>()
                                .eq(ExperimentRunEntity::getTenantId, tenantId)
                                .eq(ExperimentRunEntity::getWorkspaceId, workspaceId)
                                .eq(ExperimentRunEntity::getAppId, appId)
                                .eq(ExperimentRunEntity::getEnvironmentId, environmentId)
                                .eq(ExperimentRunEntity::getExperimentRunId, experimentRunId)
                                .eq(ExperimentRunEntity::getRowStatus, "ACTIVE")
                                .last("LIMIT 1"));
        if (value == null) {
            throw new IllegalArgumentException("experiment run does not exist in trusted scope");
        }
        return value;
    }

    private static TenantContext requireScope(
            String tenantId, String workspaceId, String appId, String environmentId) {
        TenantContext context = TenantContextHolder.require();
        if (!context.sameScope(tenantId, workspaceId, appId, environmentId)) {
            throw new IllegalArgumentException("scope does not match trusted tenant context");
        }
        return context;
    }

    private static void validateRuleVersionIds(List<String> values) {
        if (values == null || values.isEmpty() || values.size() > MAX_RULE_VERSIONS) {
            throw new IllegalArgumentException(
                    "ruleVersionIds must contain between 1 and 100 values");
        }
        if (values.stream().anyMatch(value -> value == null || value.isBlank())) {
            throw new IllegalArgumentException("ruleVersionIds contains a blank value");
        }
        if (values.stream().distinct().count() != values.size()) {
            throw new IllegalArgumentException("ruleVersionIds contains duplicate values");
        }
    }

    private static void requireRequestId(String requestId) {
        require(requestId, "X-Request-Id");
    }

    private static void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }

    private static String upper(String value, String name) {
        require(value, name);
        return value.trim().toUpperCase();
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalArgumentException("experiment metadata is not valid JSON", exception);
        }
    }

    private String checksum(Object value) {
        try {
            String canonical =
                    objectMapper
                            .writer()
                            .with(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                            .writeValueAsString(value);
            return HexFormat.of()
                    .formatHex(
                            MessageDigest.getInstance("SHA-256")
                                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (JsonProcessingException | NoSuchAlgorithmException exception) {
            throw new IllegalStateException("failed to checksum experiment input", exception);
        }
    }

    private static LocalDateTime fromEpochMillis(Long value) {
        return value == null
                ? null
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(value), ZoneOffset.UTC);
    }

    private static Long toEpochMillis(LocalDateTime value) {
        return value == null ? null : value.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    private static DatasetView toView(EvaluationDatasetEntity value) {
        return new DatasetView(
                value.getDatasetId(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getDatasetName(),
                value.getEventType(),
                value.getSourceType(),
                value.getFilterJson(),
                value.getSampleCount(),
                toEpochMillis(value.getEventTimeFrom()),
                toEpochMillis(value.getEventTimeTo()),
                value.getFeatureSnapshotVersion(),
                toEpochMillis(value.getLabelCutoffAt()),
                value.getContentUri(),
                value.getContentSha256(),
                value.getStatus(),
                value.getSideEffectMode(),
                value.getCreatedAt());
    }

    private static RunView toView(ExperimentRunEntity value) {
        return new RunView(
                value.getExperimentRunId(),
                value.getDatasetId(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getRunName(),
                value.getRunMode(),
                value.getRuntimeProfileVersion(),
                value.getCandidateRuleVersionsJson(),
                value.getStatus(),
                value.getSideEffectMode(),
                value.getSampleCount(),
                value.getProcessedCount(),
                value.getMatchedCount(),
                value.getErrorCount(),
                value.getStartedAt(),
                value.getFinishedAt(),
                value.getFailureCode(),
                value.getCreatedAt());
    }

    private static EvaluationFact toContract(EvaluationFactEntity value) {
        return new EvaluationFact(
                value.getEvaluationFactId(),
                value.getExperimentRunId(),
                value.getDatasetId(),
                value.getTenantId(),
                value.getWorkspaceId(),
                value.getAppId(),
                value.getEnvironmentId(),
                value.getSourceEventId(),
                value.getRuleVersionId(),
                value.getRuleId(),
                value.getEvaluationStatus(),
                Boolean.TRUE.equals(value.getMatched()),
                value.getRiskLevel(),
                value.getRiskScore(),
                value.getAction(),
                value.getDurationMicros(),
                value.getInputChecksum(),
                value.getExplanationJson(),
                value.getSideEffectMode(),
                value.getEvaluatedAt().toInstant(ZoneOffset.UTC).toEpochMilli());
    }

    private static AuditCommand audit(
            TenantContext context,
            String resourceType,
            String resourceId,
            String operation,
            String requestId,
            String traceId) {
        return new AuditCommand(
                context,
                resourceType,
                resourceId,
                operation,
                "POST",
                "/api/v1/experiments",
                201,
                "side effects suppressed",
                null,
                resourceId,
                requestId,
                traceId);
    }
}
