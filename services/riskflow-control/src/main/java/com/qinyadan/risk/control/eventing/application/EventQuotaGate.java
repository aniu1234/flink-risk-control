package com.qinyadan.risk.control.eventing.application;

import com.qinyadan.risk.contracts.event.EventEnvelope;

public interface EventQuotaGate {
    Reservation consume(EventEnvelope event);

    void release(Reservation reservation);

    static EventQuotaGate noop() {
        return new EventQuotaGate() {
            public Reservation consume(EventEnvelope event) {
                return Reservation.unlimited();
            }

            public void release(Reservation reservation) {}
        };
    }

    record Reservation(
            boolean consumed,
            String counterKey,
            String dedupeKey,
            String metricCode,
            String period,
            String limitType,
            long used,
            Long limit,
            Integer thresholdPercent) {
        public static Reservation unlimited() {
            return new Reservation(
                    false, null, null, "event.ingested", "", "UNLIMITED", 0L, null, null);
        }
    }
}
