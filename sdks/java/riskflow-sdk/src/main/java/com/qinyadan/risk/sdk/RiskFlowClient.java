package com.qinyadan.risk.sdk;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

public final class RiskFlowClient implements AutoCloseable {
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {};
    private final URI base;
    private final String auth;
    private final HttpClient http =
            HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final ObjectMapper json = new ObjectMapper();

    public RiskFlowClient(String baseUrl, String keyId, String secret) {
        base = URI.create(baseUrl);
        auth = "RiskFlowKey " + keyId + ":" + secret;
    }

    public Map<String, Object> ingest(Event event) {
        return post("/openapi/v1/events/ingest", event);
    }

    public Map<String, Object> decide(Map<String, Object> request) {
        return post("/openapi/v1/decisions/evaluate", request);
    }

    private Map<String, Object> post(String path, Object body) {
        try {
            HttpRequest request =
                    HttpRequest.newBuilder(base.resolve(path))
                            .timeout(Duration.ofSeconds(3))
                            .header("Authorization", auth)
                            .header("Content-Type", "application/json")
                            .header("X-Request-Id", UUID.randomUUID().toString())
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            json.writeValueAsString(body)))
                            .build();
            HttpResponse<String> response =
                    http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300)
                throw new RiskFlowException(response.statusCode(), response.body());
            return json.readValue(response.body(), MAP);
        } catch (RiskFlowException e) {
            throw e;
        } catch (Exception e) {
            throw new RiskFlowException(0, e.getMessage());
        }
    }

    public record Event(
            String eventId,
            String subjectType,
            String subjectId,
            String eventType,
            String schemaVersion,
            long occurredAt,
            Map<String, Object> payload) {
        public static Event of(String type, String subject, Map<String, Object> payload) {
            return new Event(
                    "evt_" + UUID.randomUUID().toString().replace("-", "").substring(0, 22),
                    "USER",
                    subject,
                    type,
                    "v1",
                    System.currentTimeMillis(),
                    payload);
        }
    }

    public static final class RiskFlowException extends RuntimeException {
        public final int statusCode;

        public RiskFlowException(int status, String message) {
            super(message);
            statusCode = status;
        }
    }

    public void close() {}
}
