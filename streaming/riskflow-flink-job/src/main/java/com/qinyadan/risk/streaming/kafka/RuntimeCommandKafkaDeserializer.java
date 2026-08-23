package com.qinyadan.risk.streaming.kafka;

import com.qinyadan.risk.contracts.release.RuntimeCommand;
import java.nio.charset.StandardCharsets;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.connector.kafka.source.reader.deserializer.KafkaRecordDeserializationSchema;
import org.apache.flink.util.Collector;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.header.Header;

/** Preserves the runtime command event-type header required by PREPARE/ACTIVATE handling. */
public final class RuntimeCommandKafkaDeserializer
        implements KafkaRecordDeserializationSchema<RuntimeCommand> {
    private static final long serialVersionUID = 1L;

    @Override
    public void deserialize(
            ConsumerRecord<byte[], byte[]> record, Collector<RuntimeCommand> output) {
        Header header = record.headers().lastHeader("event-type");
        String key = string(record.key());
        String eventType = header == null ? key : string(header.value());
        output.collect(new RuntimeCommand(key, eventType, string(record.value())));
    }

    @Override
    public TypeInformation<RuntimeCommand> getProducedType() {
        return TypeInformation.of(RuntimeCommand.class);
    }

    private static String string(byte[] value) {
        return value == null ? null : new String(value, StandardCharsets.UTF_8);
    }
}
