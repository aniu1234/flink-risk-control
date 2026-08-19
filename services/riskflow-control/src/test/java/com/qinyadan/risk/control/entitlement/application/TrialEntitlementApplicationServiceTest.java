package com.qinyadan.risk.control.entitlement.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.entitlement.api.TrialEntitlementView;
import com.qinyadan.risk.control.entitlement.infrastructure.EntitlementSnapshotMapper;
import com.qinyadan.risk.control.entitlement.infrastructure.PlanEntity;
import com.qinyadan.risk.control.entitlement.infrastructure.PlanMapper;
import com.qinyadan.risk.control.entitlement.infrastructure.TenantSubscriptionMapper;
import org.junit.jupiter.api.Test;

class TrialEntitlementApplicationServiceTest {
    private final PlanMapper planMapper = mock(PlanMapper.class);
    private final TenantSubscriptionMapper subscriptionMapper =
            mock(TenantSubscriptionMapper.class);
    private final EntitlementSnapshotMapper snapshotMapper = mock(EntitlementSnapshotMapper.class);
    private final TrialEntitlementApplicationService service =
            new TrialEntitlementApplicationService(
                    planMapper, subscriptionMapper, snapshotMapper, new ObjectMapper());

    @Test
    void createsImmutableTrialSubscriptionAndEntitlementSnapshot() {
        PlanEntity plan = new PlanEntity();
        plan.setPlanId("pln_0000000000000000000001");
        plan.setPlanCode("trial");
        plan.setPlanVersion("v1");
        plan.setTrialDays(14);
        plan.setIncludedDecisions(100_000L);
        plan.setIncludedEvents(1_000_000L);
        plan.setMaxQpsDefault(100);
        plan.setFeatureFlagsJson("{\"streaming\":true}");
        when(planMapper.selectOne(any())).thenReturn(plan);
        when(subscriptionMapper.selectOne(any())).thenReturn(null);
        when(subscriptionMapper.insert(any())).thenReturn(1);
        when(snapshotMapper.insert(any())).thenReturn(1);

        TrialEntitlementView result =
                service.createTrial(
                        "ten_0000000000000000000001",
                        "trial",
                        "v1",
                        "operator-1",
                        "request-1",
                        "trace-1");

        assertEquals("TRIAL", result.status());
        assertEquals(100_000L, result.decisionQuota());
        assertEquals(1_000_000L, result.eventQuota());
    }
}
