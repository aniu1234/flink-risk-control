package com.qinyadan.risk.contracts.release;

public record RuntimeAck(
        String releaseId,
        String tenantId,
        String appId,
        String workspaceId,
        String environmentId,
        String runtimeType,
        String instanceId,
        String stage,
        String status,
        String runtimeVersion,
        String message) {}
