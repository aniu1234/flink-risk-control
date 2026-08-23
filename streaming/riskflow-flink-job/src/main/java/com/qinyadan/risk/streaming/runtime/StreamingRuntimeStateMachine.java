package com.qinyadan.risk.streaming.runtime;

/** Deterministic PREPARE/ACTIVATE transitions shared by the Flink operator and unit tests. */
public final class StreamingRuntimeStateMachine {
    private StreamingRuntimeStateMachine() {}

    public static StreamingRuntimeSlot apply(
            StreamingRuntimeSlot current, DecodedRuntimeCommand command) {
        StreamingRuntimeSlot slot = current == null ? StreamingRuntimeSlot.empty() : current;
        StreamingRuntimeSnapshot incoming = command.snapshot();
        if (!command.activate()) return prepare(slot, incoming, command.rollback());

        if (slot.active() != null && slot.active().version() == incoming.version()) return slot;
        if (!command.rollback()
                && slot.active() != null
                && slot.active().version() > incoming.version()) return slot;
        StreamingRuntimeSlot prepared = prepare(slot, incoming, command.rollback());
        if (prepared.prepared() == null || prepared.prepared().version() != incoming.version()) {
            throw new IllegalStateException("runtime snapshot version was not prepared");
        }
        return new StreamingRuntimeSlot(prepared.prepared(), null);
    }

    private static StreamingRuntimeSlot prepare(
            StreamingRuntimeSlot slot, StreamingRuntimeSnapshot incoming, boolean rollback) {
        if (!rollback && slot.active() != null && slot.active().version() >= incoming.version())
            return slot;
        if (!rollback && slot.prepared() != null && slot.prepared().version() >= incoming.version())
            return slot;
        return new StreamingRuntimeSlot(slot.active(), incoming);
    }
}
