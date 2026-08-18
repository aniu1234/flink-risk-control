package com.qinyadan.risk.control.tenant.api;

public record CreateEnvironmentRequest(
        String environment,
        String decisionMode,
        String failPolicy,
        String staticFailAction,
        Integer decisionTimeoutMs,
        Integer maxQps,
        Integer maxBurst,
        Integer queueTimeoutMs,
        Integer circuitBreakerWindowSec,
        Integer failureThreshold,
        String routingNamespace,
        String resourceRouteId
) {
}
