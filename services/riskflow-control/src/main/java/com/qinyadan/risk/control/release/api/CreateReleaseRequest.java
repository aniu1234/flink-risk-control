package com.qinyadan.risk.control.release.api;

public record CreateReleaseRequest(
        String ruleSetId,
        String releaseType,
        String releaseNote,
        Integer expectedRuntimeCount,
        Integer ackTimeoutSeconds,
        Integer maxDeploymentAttempts,
        Boolean autoRollback) {}
