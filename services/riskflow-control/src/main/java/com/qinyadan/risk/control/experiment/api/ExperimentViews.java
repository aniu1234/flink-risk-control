package com.qinyadan.risk.control.experiment.api;

import com.qinyadan.risk.contracts.experiment.EvaluationFact;
import java.time.LocalDateTime;
import java.util.List;

public final class ExperimentViews {
    private ExperimentViews() {}

    public record DatasetView(
            String datasetId,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String datasetName,
            String eventType,
            String sourceType,
            String filterJson,
            long sampleCount,
            Long eventTimeFrom,
            Long eventTimeTo,
            String featureSnapshotVersion,
            Long labelCutoffAt,
            String contentUri,
            String contentSha256,
            String status,
            String sideEffectMode,
            LocalDateTime createdAt) {}

    public record RunView(
            String experimentRunId,
            String datasetId,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String runName,
            String runMode,
            String runtimeProfileVersion,
            String candidateRuleVersionsJson,
            String status,
            String sideEffectMode,
            long sampleCount,
            long processedCount,
            long matchedCount,
            long errorCount,
            LocalDateTime startedAt,
            LocalDateTime finishedAt,
            String failureCode,
            LocalDateTime createdAt) {}

    public record SimulationView(
            RunView run,
            String finalRiskLevel,
            int finalRiskScore,
            String finalAction,
            List<EvaluationFact> facts) {}
}
