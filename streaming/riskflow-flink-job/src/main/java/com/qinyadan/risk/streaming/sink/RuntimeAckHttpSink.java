package com.qinyadan.risk.streaming.sink;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.release.RuntimeAck;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.apache.flink.api.connector.sink2.Sink;
import org.apache.flink.api.connector.sink2.SinkWriter;
import org.apache.flink.api.connector.sink2.WriterInitContext;

/** Bounded HTTP adapter that reports each Flink subtask PREPARE/ACTIVATE acknowledgement. */
public final class RuntimeAckHttpSink implements Sink<RuntimeAck> {
    private final String controlBaseUrl;
    private final long timeoutMillis;

    public RuntimeAckHttpSink(String controlBaseUrl, long timeoutMillis) {
        this.controlBaseUrl = stripTrailingSlash(controlBaseUrl);
        this.timeoutMillis = Math.max(100, timeoutMillis);
    }

    @Override
    public SinkWriter<RuntimeAck> createWriter(WriterInitContext context) {
        return new Writer(controlBaseUrl, timeoutMillis);
    }

    private static final class Writer implements SinkWriter<RuntimeAck> {
        private final String controlBaseUrl;
        private final Duration timeout;
        private final ObjectMapper objectMapper = new ObjectMapper();
        private final HttpClient httpClient;

        private Writer(String controlBaseUrl, long timeoutMillis) {
            this.controlBaseUrl = controlBaseUrl;
            this.timeout = Duration.ofMillis(timeoutMillis);
            this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        }

        @Override
        public void write(RuntimeAck ack, Context context)
                throws IOException, InterruptedException {
            String serviceAssertion = System.getenv("RISKFLOW_INTERNAL_SERVICE_ASSERTION");
            if (serviceAssertion == null || serviceAssertion.length() < 32) {
                throw new IOException("runtime ACK service assertion is not configured");
            }
            String path = "/internal/v1/releases/acks";
            HttpRequest request =
                    HttpRequest.newBuilder(URI.create(controlBaseUrl + path))
                            .timeout(timeout)
                            .header("Content-Type", "application/json")
                            .header("X-RiskFlow-Service-Assertion", serviceAssertion)
                            .header(
                                    "X-Request-Id",
                                    ack.releaseId() + ":" + ack.instanceId() + ":" + ack.stage())
                            .POST(
                                    HttpRequest.BodyPublishers.ofByteArray(
                                            objectMapper.writeValueAsBytes(ack)))
                            .build();
            HttpResponse<Void> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() >= 300) {
                throw new IOException("control ACK rejected: HTTP " + response.statusCode());
            }
        }

        @Override
        public void flush(boolean endOfInput) {}

        @Override
        public void close() {}
    }

    private static String stripTrailingSlash(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("controlBaseUrl must not be blank");
        }
        return value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
    }
}
