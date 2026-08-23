package com.qinyadan.risk.streaming.routing;

import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.streaming.key.TenantSubjectKey;
import java.time.Duration;
import org.apache.flink.api.common.state.MapState;
import org.apache.flink.api.common.state.MapStateDescriptor;
import org.apache.flink.api.common.state.StateTtlConfig;
import org.apache.flink.api.common.typeinfo.Types;
import org.apache.flink.streaming.api.functions.KeyedProcessFunction;
import org.apache.flink.util.Collector;
import org.apache.flink.util.OutputTag;

/** Rejects duplicate and already-late events before they can mutate CEP state. */
public final class ScopedEventGuardFunction
        extends KeyedProcessFunction<TenantSubjectKey, EventEnvelope, EventEnvelope> {
    public static final OutputTag<EventEnvelope> LATE_EVENTS =
            new OutputTag<>("late-events", Types.POJO(EventEnvelope.class));

    private final Duration deduplicationTtl;
    private transient MapState<String, Long> processedEventIds;

    public ScopedEventGuardFunction(Duration deduplicationTtl) {
        if (deduplicationTtl == null
                || deduplicationTtl.isNegative()
                || deduplicationTtl.isZero()) {
            throw new IllegalArgumentException("deduplicationTtl must be positive");
        }
        this.deduplicationTtl = deduplicationTtl;
    }

    @Override
    public void open(org.apache.flink.api.common.functions.OpenContext openContext)
            throws Exception {
        MapStateDescriptor<String, Long> descriptor =
                new MapStateDescriptor<>("processed-event-ids-v1", Types.STRING, Types.LONG);
        descriptor.enableTimeToLive(
                StateTtlConfig.newBuilder(deduplicationTtl)
                        .setUpdateType(StateTtlConfig.UpdateType.OnCreateAndWrite)
                        .setStateVisibility(StateTtlConfig.StateVisibility.NeverReturnExpired)
                        .build());
        processedEventIds = getRuntimeContext().getMapState(descriptor);
    }

    @Override
    public void processElement(
            EventEnvelope event, Context context, Collector<EventEnvelope> output)
            throws Exception {
        event.validate();
        long watermark = context.timerService().currentWatermark();
        if (watermark != Long.MIN_VALUE && event.getOccurredAt() <= watermark) {
            context.output(LATE_EVENTS, event);
            return;
        }
        if (processedEventIds.contains(event.getEventId())) return;
        processedEventIds.put(event.getEventId(), event.getOccurredAt());
        output.collect(event);
    }
}
