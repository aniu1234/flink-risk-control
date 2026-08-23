package com.qinyadan.risk.streaming;

import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.event.ActivityEvent;
import com.qinyadan.risk.contracts.event.Event;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.LoginEvent;
import com.qinyadan.risk.contracts.event.OrderEvent;
import com.qinyadan.risk.contracts.release.RuntimeAck;
import com.qinyadan.risk.contracts.release.RuntimeCommand;
import com.qinyadan.risk.streaming.cep.ActivityCepJob;
import com.qinyadan.risk.streaming.cep.LoginCepJob;
import com.qinyadan.risk.streaming.cep.OrderCepJob;
import com.qinyadan.risk.streaming.cep.PatternMatchResult;
import com.qinyadan.risk.streaming.kafka.KafkaSourceFactory;
import com.qinyadan.risk.streaming.key.TenantSubjectKey;
import com.qinyadan.risk.streaming.routing.EventEnvelopeMapper;
import com.qinyadan.risk.streaming.routing.ScopedEventGuardFunction;
import com.qinyadan.risk.streaming.runtime.ScopedStreamingDecisionFunction;
import com.qinyadan.risk.streaming.sink.KafkaSinkFactory;
import com.qinyadan.risk.streaming.sink.RuntimeAckHttpSink;
import java.time.Duration;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.streaming.api.CheckpointingMode;
import org.apache.flink.streaming.api.datastream.BroadcastStream;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.datastream.SingleOutputStreamOperator;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;

/** RiskFlow SaaS streaming decision job. */
public final class RiskControlApplication {
    private RiskControlApplication() {}

    public static void main(String[] args) throws Exception {
        JobOptions options = JobOptions.parse(args);
        StreamExecutionEnvironment environment =
                StreamExecutionEnvironment.getExecutionEnvironment();
        environment.setParallelism(options.parallelism());
        environment.enableCheckpointing(
                options.checkpointIntervalMs(), CheckpointingMode.EXACTLY_ONCE);

        DataStream<EventEnvelope> source =
                environment.fromSource(
                        KafkaSourceFactory.createEnvelopeSource(
                                options.kafkaBootstrapServers(),
                                options.eventTopic(),
                                options.eventGroupId()),
                        WatermarkStrategy.<EventEnvelope>forBoundedOutOfOrderness(
                                        Duration.ofSeconds(options.maxOutOfOrderSeconds()))
                                .withTimestampAssigner((event, ignored) -> event.getOccurredAt())
                                .withIdleness(Duration.ofSeconds(options.idlePartitionSeconds())),
                        "risk-event-envelope-source");

        SingleOutputStreamOperator<EventEnvelope> guarded =
                source.keyBy(TenantSubjectKey::from)
                        .process(
                                new ScopedEventGuardFunction(
                                        Duration.ofHours(options.deduplicationTtlHours())))
                        .name("tenant-event-deduplication-and-late-guard");
        guarded.getSideOutput(ScopedEventGuardFunction.LATE_EVENTS)
                .sinkTo(
                        KafkaSinkFactory.createEventEnvelopeSink(
                                options.kafkaBootstrapServers(),
                                options.lateEventTopic(),
                                options.transactionalIdPrefix() + "-late",
                                options.kafkaTransactionTimeoutMs()))
                .name("late-event-kafka-sink");

        DataStream<Event> events =
                guarded.map(new EventEnvelopeMapper()).returns(Event.class).name("event-router");
        DataStream<LoginEvent> logins =
                events.filter(LoginEvent.class::isInstance)
                        .map(LoginEvent.class::cast)
                        .returns(LoginEvent.class)
                        .name("login-events");
        DataStream<OrderEvent> orders =
                events.filter(OrderEvent.class::isInstance)
                        .map(OrderEvent.class::cast)
                        .returns(OrderEvent.class)
                        .name("order-events");
        DataStream<ActivityEvent> activities =
                events.filter(ActivityEvent.class::isInstance)
                        .map(ActivityEvent.class::cast)
                        .returns(ActivityEvent.class)
                        .name("activity-events");

        DataStream<PatternMatchResult> matches =
                LoginCepJob.process(logins.keyBy(TenantSubjectKey::from))
                        .union(
                                OrderCepJob.process(orders.keyBy(TenantSubjectKey::from)),
                                ActivityCepJob.process(activities.keyBy(TenantSubjectKey::from)));

        DataStream<RuntimeCommand> commands =
                environment.fromSource(
                        KafkaSourceFactory.createRuntimeCommandSource(
                                options.kafkaBootstrapServers(),
                                options.runtimeCommandTopic(),
                                options.runtimeCommandGroupId()),
                        WatermarkStrategy.noWatermarks(),
                        "runtime-command-source");
        BroadcastStream<RuntimeCommand> runtimeBroadcast =
                commands.broadcast(ScopedStreamingDecisionFunction.RUNTIME_STATE);

        SingleOutputStreamOperator<DecisionFact> facts =
                matches.keyBy(RiskControlApplication::keyOf)
                        .connect(runtimeBroadcast)
                        .process(
                                new ScopedStreamingDecisionFunction(
                                        options.runtimeInstancePrefix()))
                        .name("tenant-scoped-streaming-decision");
        facts.sinkTo(
                        KafkaSinkFactory.createDecisionFactSink(
                                options.kafkaBootstrapServers(),
                                options.decisionFactTopic(),
                                options.transactionalIdPrefix() + "-fact",
                                options.kafkaTransactionTimeoutMs()))
                .name("decision-fact-kafka-sink");

        DataStream<RuntimeAck> acknowledgements =
                facts.getSideOutput(ScopedStreamingDecisionFunction.RUNTIME_ACKS);
        acknowledgements
                .sinkTo(
                        new RuntimeAckHttpSink(
                                options.controlBaseUrl(), options.runtimeAckTimeoutMs()))
                .name("runtime-ack-control-sink");

        environment.execute("riskflow-tenant-scoped-streaming-decision-v1");
    }

    private static TenantSubjectKey keyOf(PatternMatchResult match) {
        return new TenantSubjectKey(
                match.getTenantId(),
                match.getWorkspaceId(),
                match.getAppId(),
                match.getEnvironment(),
                match.getSubjectType(),
                TenantSubjectKey.sha256(match.getUserId()));
    }

    record JobOptions(
            String kafkaBootstrapServers,
            String eventTopic,
            String lateEventTopic,
            String decisionFactTopic,
            String runtimeCommandTopic,
            String eventGroupId,
            String runtimeCommandGroupId,
            String transactionalIdPrefix,
            String runtimeInstancePrefix,
            String controlBaseUrl,
            int parallelism,
            long checkpointIntervalMs,
            int kafkaTransactionTimeoutMs,
            long runtimeAckTimeoutMs,
            long maxOutOfOrderSeconds,
            long idlePartitionSeconds,
            long deduplicationTtlHours) {

        static JobOptions parse(String[] args) {
            return new JobOptions(
                    value(args, "--kafka.bootstrap.servers", "localhost:9092"),
                    value(args, "--event.topic", "risk.event.ingest.v1"),
                    value(args, "--late-event.topic", "risk.event.late.v1"),
                    value(args, "--decision-fact.topic", "risk.decision.fact.v1"),
                    value(args, "--runtime-command.topic", "riskflow.config.commands"),
                    value(args, "--event.group-id", "riskflow-streaming-events-v1"),
                    value(args, "--runtime-command.group-id", "riskflow-streaming-runtime-v1"),
                    value(args, "--transactional-id-prefix", "riskflow-streaming-v1"),
                    value(args, "--runtime-instance-prefix", "flink-streaming"),
                    value(args, "--control.base-url", "http://localhost:8080"),
                    integer(args, "--parallelism", 4),
                    positiveLong(args, "--checkpoint.interval.ms", 60_000),
                    integer(args, "--kafka.transaction.timeout.ms", 600_000),
                    positiveLong(args, "--runtime-ack.timeout.ms", 3_000),
                    positiveLong(args, "--max-out-of-order.seconds", 5),
                    positiveLong(args, "--idle-partition.seconds", 60),
                    positiveLong(args, "--deduplication-ttl.hours", 24));
        }

        private static String value(String[] args, String key, String fallback) {
            for (int index = 0; index < args.length - 1; index++) {
                if (key.equals(args[index])) return args[index + 1];
            }
            return fallback;
        }

        private static int integer(String[] args, String key, int fallback) {
            long value = positiveLong(args, key, fallback);
            if (value > Integer.MAX_VALUE) {
                throw new IllegalArgumentException(key + " is too large");
            }
            return (int) value;
        }

        private static long positiveLong(String[] args, String key, long fallback) {
            long value = Long.parseLong(value(args, key, Long.toString(fallback)));
            if (value <= 0) throw new IllegalArgumentException(key + " must be positive");
            return value;
        }
    }
}
