package com.qinyadan.risk.control.release.api;

import java.time.LocalDateTime;

public final class ReleaseViews {
    private ReleaseViews() {}

    public record ReleaseView(
            String releaseId,
            String releaseNo,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            String releaseType,
            String releaseStatus,
            String sourceRuntimeSnapshotId,
            String targetRuntimeSnapshotId,
            String rolloutPlanJson,
            String deploymentStage,
            Integer deploymentAttemptCount,
            Integer maxDeploymentAttempts,
            Integer ackTimeoutSeconds,
            LocalDateTime ackDeadlineAt,
            Boolean autoRollback,
            String rollbackOfReleaseId,
            String rollbackReleaseId,
            String failureCode,
            String failureMessage,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {}

    public record SnapshotView(
            String snapshotId,
            String releaseId,
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            Long snapshotVersion,
            String contentUri,
            Long contentSizeBytes,
            String contentSha256,
            String snapshotStatus,
            Integer maxRuleCount,
            Integer ruleSetCount,
            LocalDateTime compiledAt) {}

    public record RuntimeAckView(
            String ackId,
            String releaseId,
            String runtimeType,
            String instanceId,
            String stage,
            String status,
            String runtimeVersion,
            String message,
            LocalDateTime receivedAt) {}
}
