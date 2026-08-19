package com.qinyadan.risk.control.eventing.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class RedisEventQuotaGateTest {
    @Test
    void emitsEachThresholdOnlyWhenItIsCrossed() {
        assertEquals(70, RedisEventQuotaGate.crossedThreshold(69, 70, 100));
        assertEquals(85, RedisEventQuotaGate.crossedThreshold(84, 85, 100));
        assertEquals(100, RedisEventQuotaGate.crossedThreshold(99, 100, 100));
        assertNull(RedisEventQuotaGate.crossedThreshold(70, 71, 100));
    }
}
