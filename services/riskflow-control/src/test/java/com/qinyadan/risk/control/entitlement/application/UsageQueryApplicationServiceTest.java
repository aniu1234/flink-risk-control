package com.qinyadan.risk.control.entitlement.application;

import org.junit.jupiter.api.Test;
import java.time.YearMonth;
import static org.junit.jupiter.api.Assertions.*;

class UsageQueryApplicationServiceTest {
    @Test void calculatesStableUsageProjection() {
        assertEquals(85D, UsageQueryApplicationService.ratio(85, 100L));
        assertEquals(85, UsageQueryApplicationService.threshold(85, 100L));
        assertNull(UsageQueryApplicationService.threshold(69, 100L));
        assertEquals(12, UsageQueryApplicationService.forecast(12, YearMonth.now().minusMonths(1)));
    }
}
