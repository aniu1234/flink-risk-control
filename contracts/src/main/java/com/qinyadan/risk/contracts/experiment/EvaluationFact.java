package com.qinyadan.risk.contracts.experiment;

/** Immutable, side-effect-free result produced by simulation or historical replay. */
public record EvaluationFact(
        String evaluationFactId,
        String experimentRunId,
        String datasetId,
        String tenantId,
        String workspaceId,
        String appId,
        String environment,
        String sourceEventId,
        String ruleVersionId,
        String ruleId,
        String evaluationStatus,
        boolean matched,
        String riskLevel,
        int riskScore,
        String action,
        long durationMicros,
        String inputChecksum,
        String explanationJson,
        String sideEffectMode,
        long evaluatedAt) {

    public EvaluationFact {
        require(evaluationFactId, "evaluationFactId");
        require(experimentRunId, "experimentRunId");
        require(datasetId, "datasetId");
        require(tenantId, "tenantId");
        require(workspaceId, "workspaceId");
        require(appId, "appId");
        require(environment, "environment");
        require(sourceEventId, "sourceEventId");
        require(ruleVersionId, "ruleVersionId");
        require(ruleId, "ruleId");
        require(evaluationStatus, "evaluationStatus");
        require(riskLevel, "riskLevel");
        require(action, "action");
        require(inputChecksum, "inputChecksum");
        if (!"SUPPRESSED".equals(sideEffectMode)) {
            throw new IllegalArgumentException("evaluation sideEffectMode must be SUPPRESSED");
        }
        if (riskScore < 0 || riskScore > 100) {
            throw new IllegalArgumentException("riskScore must be between 0 and 100");
        }
        if (durationMicros < 0 || evaluatedAt <= 0) {
            throw new IllegalArgumentException("evaluation timing is invalid");
        }
    }

    private static void require(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
    }
}
