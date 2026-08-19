package com.qinyadan.risk.contracts.lifecycle;

public record TenantLifecycleActivityResult(
        String taskId,
        String stepCode,
        String status,
        long affectedResources,
        String detail
) {
}
