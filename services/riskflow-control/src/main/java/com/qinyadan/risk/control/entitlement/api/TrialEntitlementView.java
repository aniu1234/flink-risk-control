package com.qinyadan.risk.control.entitlement.api;

import java.time.LocalDateTime;

public record TrialEntitlementView(
        String subscriptionId,
        String entitlementSnapshotId,
        String tenantId,
        String planCode,
        String planVersion,
        String status,
        Long decisionQuota,
        Long eventQuota,
        LocalDateTime effectiveFrom,
        LocalDateTime effectiveTo
) {
}
