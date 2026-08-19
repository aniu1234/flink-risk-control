package com.qinyadan.risk.control.release.api;

public record ReleaseAckRequest(
        String workspaceId,
        String runtimeType,
        String instanceId,
        String stage,
        String status,
        String runtimeVersion,
        String message) {}
