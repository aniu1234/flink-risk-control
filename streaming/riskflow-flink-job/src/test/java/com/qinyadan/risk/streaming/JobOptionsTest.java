package com.qinyadan.risk.streaming;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class JobOptionsTest {
    @Test
    void usesBrokerCompatibleKafkaTransactionTimeoutByDefault() {
        RiskControlApplication.JobOptions options =
                RiskControlApplication.JobOptions.parse(new String[0]);

        assertEquals(600_000, options.kafkaTransactionTimeoutMs());
    }

    @Test
    void acceptsPositiveKafkaTransactionTimeoutOverride() {
        RiskControlApplication.JobOptions options =
                RiskControlApplication.JobOptions.parse(
                        new String[] {"--kafka.transaction.timeout.ms", "420000"});

        assertEquals(420_000, options.kafkaTransactionTimeoutMs());
    }

    @Test
    void rejectsNonPositiveKafkaTransactionTimeout() {
        assertThrows(
                IllegalArgumentException.class,
                () ->
                        RiskControlApplication.JobOptions.parse(
                                new String[] {"--kafka.transaction.timeout.ms", "0"}));
    }
}
