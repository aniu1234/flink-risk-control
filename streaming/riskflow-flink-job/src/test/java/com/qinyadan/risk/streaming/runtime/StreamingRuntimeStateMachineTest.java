package com.qinyadan.risk.streaming.runtime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class StreamingRuntimeStateMachineTest {
    private final RuntimeCommandDecoder decoder = new RuntimeCommandDecoder();
    private final RuntimeCommandDecoderTest fixtures = new RuntimeCommandDecoderTest();

    @Test
    void activatesPreparedSnapshotAndIgnoresOlderCommands() throws Exception {
        StreamingRuntimeSlot prepared =
                StreamingRuntimeStateMachine.apply(
                        StreamingRuntimeSlot.empty(),
                        decoder.decode(fixtures.command("CONFIG_PREPARE_REQUESTED", 7)));
        StreamingRuntimeSlot active =
                StreamingRuntimeStateMachine.apply(
                        prepared, decoder.decode(fixtures.command("CONFIG_ACTIVATE_REQUESTED", 7)));
        StreamingRuntimeSlot afterStale =
                StreamingRuntimeStateMachine.apply(
                        active, decoder.decode(fixtures.command("CONFIG_PREPARE_REQUESTED", 6)));

        assertEquals(7, afterStale.active().version());
        assertNull(afterStale.prepared());
    }

    @Test
    void keepsLastGoodActiveWhileANewerVersionIsOnlyPrepared() throws Exception {
        StreamingRuntimeSlot active =
                StreamingRuntimeStateMachine.apply(
                        StreamingRuntimeStateMachine.apply(
                                StreamingRuntimeSlot.empty(),
                                decoder.decode(fixtures.command("CONFIG_PREPARE_REQUESTED", 7))),
                        decoder.decode(fixtures.command("CONFIG_ACTIVATE_REQUESTED", 7)));
        StreamingRuntimeSlot next =
                StreamingRuntimeStateMachine.apply(
                        active, decoder.decode(fixtures.command("CONFIG_PREPARE_REQUESTED", 8)));

        assertEquals(7, next.active().version());
        assertEquals(8, next.prepared().version());
    }

    @Test
    void explicitlyRollsBackToAnOlderPreparedSnapshot() throws Exception {
        StreamingRuntimeSlot active =
                StreamingRuntimeStateMachine.apply(
                        StreamingRuntimeStateMachine.apply(
                                StreamingRuntimeSlot.empty(),
                                decoder.decode(fixtures.command("CONFIG_PREPARE_REQUESTED", 8))),
                        decoder.decode(fixtures.command("CONFIG_ACTIVATE_REQUESTED", 8)));
        StreamingRuntimeSlot rollbackPrepared =
                StreamingRuntimeStateMachine.apply(
                        active,
                        decoder.decode(fixtures.command("CONFIG_PREPARE_REQUESTED", 7, true)));
        StreamingRuntimeSlot rolledBack =
                StreamingRuntimeStateMachine.apply(
                        rollbackPrepared,
                        decoder.decode(fixtures.command("CONFIG_ROLLBACK_REQUESTED", 7)));

        assertEquals(7, rolledBack.active().version());
        assertNull(rolledBack.prepared());
    }
}
