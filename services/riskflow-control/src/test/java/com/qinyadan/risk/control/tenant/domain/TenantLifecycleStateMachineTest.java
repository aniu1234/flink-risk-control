package com.qinyadan.risk.control.tenant.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class TenantLifecycleStateMachineTest {
    @Test
    void supportsPauseSuspendAndResume() {
        assertEquals("PAUSED", TenantLifecycleStateMachine.requireTarget("PAUSE", "ACTIVE"));
        assertEquals("SUSPENDED", TenantLifecycleStateMachine.requireTarget("SUSPEND", "PAUSED"));
        assertEquals("ACTIVE", TenantLifecycleStateMachine.requireTarget("RESUME", "SUSPENDED"));
    }

    @Test
    void rejectsUnsafeTransition() {
        assertThrows(
                IllegalStateException.class,
                () -> TenantLifecycleStateMachine.requireTarget("RESUME", "ACTIVE"));
    }
}
