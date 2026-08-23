package com.qinyadan.risk.streaming.runtime;

import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.release.RuntimeAck;
import com.qinyadan.risk.contracts.release.RuntimeCommand;
import com.qinyadan.risk.streaming.cep.PatternMatchResult;
import com.qinyadan.risk.streaming.key.TenantSubjectKey;
import java.util.HashMap;
import java.util.Map;
import org.apache.flink.api.common.state.BroadcastState;
import org.apache.flink.api.common.state.MapStateDescriptor;
import org.apache.flink.api.common.state.ReadOnlyBroadcastState;
import org.apache.flink.api.common.typeinfo.TypeHint;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.streaming.api.functions.co.KeyedBroadcastProcessFunction;
import org.apache.flink.util.Collector;
import org.apache.flink.util.OutputTag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Tenant-scoped streaming evaluator with checkpointed two-phase runtime snapshots. */
public final class ScopedStreamingDecisionFunction
        extends KeyedBroadcastProcessFunction<
                TenantSubjectKey, PatternMatchResult, RuntimeCommand, DecisionFact> {
    private static final Logger log =
            LoggerFactory.getLogger(ScopedStreamingDecisionFunction.class);

    public static final MapStateDescriptor<String, StreamingRuntimeSlot> RUNTIME_STATE =
            new MapStateDescriptor<>(
                    "tenant-runtime-snapshots-v1",
                    TypeInformation.of(String.class),
                    TypeInformation.of(new TypeHint<StreamingRuntimeSlot>() {}));

    public static final OutputTag<RuntimeAck> RUNTIME_ACKS =
            new OutputTag<>("streaming-runtime-acks", TypeInformation.of(RuntimeAck.class));

    private final String instancePrefix;
    private transient RuntimeCommandDecoder decoder;
    private transient Map<String, CachedEvaluator> evaluators;

    public ScopedStreamingDecisionFunction(String instancePrefix) {
        this.instancePrefix = instancePrefix;
    }

    @Override
    public void open(org.apache.flink.api.common.functions.OpenContext openContext) {
        decoder = new RuntimeCommandDecoder();
        evaluators = new HashMap<>();
    }

    @Override
    public void processElement(
            PatternMatchResult match, ReadOnlyContext context, Collector<DecisionFact> output)
            throws Exception {
        TenantSubjectKey key = context.getCurrentKey();
        assertScope(key, match);
        ReadOnlyBroadcastState<String, StreamingRuntimeSlot> state =
                context.getBroadcastState(RUNTIME_STATE);
        StreamingRuntimeSlot slot = state.get(key.runtimeScope());
        if (slot == null || slot.active() == null) {
            output.collect(StreamingRuleEvaluator.unloaded(match));
            return;
        }
        StreamingRuntimeSnapshot active = slot.active();
        CachedEvaluator cached = evaluators.get(key.runtimeScope());
        if (cached == null || cached.version() != active.version()) {
            cached = new CachedEvaluator(active.version(), new StreamingRuleEvaluator(active));
            evaluators.put(key.runtimeScope(), cached);
        }
        output.collect(cached.evaluator().evaluate(match));
    }

    @Override
    public void processBroadcastElement(
            RuntimeCommand command, Context context, Collector<DecisionFact> output)
            throws Exception {
        DecodedRuntimeCommand decoded;
        try {
            decoded = decoder.decode(command);
        } catch (RuntimeException failure) {
            reject(command, failure, context);
            return;
        }
        String scopeKey = decoded.snapshot().scope().stableKey();
        BroadcastState<String, StreamingRuntimeSlot> state =
                context.getBroadcastState(RUNTIME_STATE);
        StreamingRuntimeSlot updated =
                StreamingRuntimeStateMachine.apply(state.get(scopeKey), decoded);
        state.put(scopeKey, updated);
        if (decoded.activate()) evaluators.remove(scopeKey);
        String stage = decoded.activate() ? "ACTIVE" : "READY";
        StreamingRuntimeSnapshot snapshot = decoded.snapshot();
        RuntimeAck ack =
                new RuntimeAck(
                        snapshot.releaseId(),
                        snapshot.scope().tenantId(),
                        snapshot.scope().workspaceId(),
                        snapshot.scope().appId(),
                        snapshot.scope().environment(),
                        "STREAMING",
                        instanceId(),
                        stage,
                        stage,
                        Long.toString(snapshot.version()),
                        decoded.activate()
                                ? "streaming snapshot activated"
                                : "streaming snapshot prepared");
        context.output(RUNTIME_ACKS, ack);
        log.info(
                "Runtime snapshot {} for scope {}, version {}, instance {}",
                stage,
                scopeKey,
                snapshot.version(),
                instanceId());
    }

    private void reject(RuntimeCommand command, RuntimeException failure, Context context) {
        try {
            RuntimeCommandIdentity identity = decoder.identity(command);
            RuntimeScopeKey scope = identity.scope();
            context.output(
                    RUNTIME_ACKS,
                    new RuntimeAck(
                            identity.releaseId(),
                            scope.tenantId(),
                            scope.workspaceId(),
                            scope.appId(),
                            scope.environment(),
                            "STREAMING",
                            instanceId(),
                            identity.stage(),
                            "FAILED",
                            Long.toString(identity.snapshotVersion()),
                            safeFailureMessage(failure)));
        } catch (RuntimeException identityFailure) {
            log.warn("Rejected an unrouteable runtime command for instance {}", instanceId());
            return;
        }
        log.warn(
                "Rejected runtime command for instance {}: {}",
                instanceId(),
                safeFailureMessage(failure));
    }

    private static String safeFailureMessage(RuntimeException failure) {
        String message = failure.getMessage();
        if (message == null || message.isBlank()) return "runtime command validation failed";
        return message.length() <= 240 ? message : message.substring(0, 240);
    }

    private String instanceId() {
        return instancePrefix + "-" + getRuntimeContext().getTaskInfo().getIndexOfThisSubtask();
    }

    private static void assertScope(TenantSubjectKey key, PatternMatchResult match) {
        String matchScope =
                String.join(
                        "|",
                        match.getTenantId(),
                        match.getWorkspaceId(),
                        match.getAppId(),
                        match.getEnvironment());
        if (!key.runtimeScope().equals(matchScope)) {
            throw new IllegalArgumentException("CEP match scope does not equal keyed scope");
        }
    }

    private record CachedEvaluator(long version, StreamingRuleEvaluator evaluator) {}
}
