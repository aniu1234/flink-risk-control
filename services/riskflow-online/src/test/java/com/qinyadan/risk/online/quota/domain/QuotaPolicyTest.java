package com.qinyadan.risk.online.quota.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class QuotaPolicyTest {
    @Test
    void hardLimitRejectsOnlyAfterIncludedUsage() {
        QuotaPolicy policy =
                new QuotaPolicy("decision.sync.request", "MONTH", "HARD", 8L, 10L, false);
        assertFalse(policy.rejects(10));
        assertTrue(policy.rejects(11));
    }

    @Test
    void softLimitWarnsWithoutRejectingOverage() {
        QuotaPolicy policy =
                new QuotaPolicy("decision.sync.request", "MONTH", "SOFT", 8L, 10L, true);
        assertTrue(policy.softThresholdReached(8));
        assertFalse(policy.rejects(11));
    }

    @Test
    void invalidThresholdOrderIsRejected() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new QuotaPolicy("decision.sync.request", "MONTH", "HARD", 11L, 10L, false));
    }
}
