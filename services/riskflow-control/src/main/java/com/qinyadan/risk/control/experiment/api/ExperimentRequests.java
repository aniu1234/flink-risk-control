package com.qinyadan.risk.control.experiment.api;

import java.util.List;
import java.util.Map;

public final class ExperimentRequests {
    private ExperimentRequests() {}

    public record CreateDatasetRequest(
            String datasetName,
            String eventType,
            String sourceType,
            Map<String, Object> filter,
            long sampleCount,
            Long eventTimeFrom,
            Long eventTimeTo,
            String featureSnapshotVersion,
            Long labelCutoffAt,
            String contentUri,
            String contentSha256) {}

    public record RunSimulationRequest(
            String runName,
            String datasetId,
            String sampleId,
            String runtimeProfileVersion,
            List<String> ruleVersionIds,
            Map<String, Object> input) {}

    public record CreateReplayRunRequest(
            String runName,
            String datasetId,
            String runtimeProfileVersion,
            List<String> ruleVersionIds) {}
}
