package com.qinyadan.risk.online.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.event.EventIngestCommand;
import com.qinyadan.risk.contracts.event.EventIngestReceipt;
import com.qinyadan.risk.online.application.EventIngestConflictException;
import com.qinyadan.risk.online.application.EventIngestGateway;
import com.qinyadan.risk.online.application.EventIngestNotFoundException;
import com.qinyadan.risk.online.quota.application.QuotaExceededException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class HttpEventIngestGateway implements EventIngestGateway {
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String baseUrl;
    private final String serviceAssertion;
    private final Duration timeout;

    public HttpEventIngestGateway(
            ObjectMapper objectMapper,
            @Value("${riskflow.control-base-url:http://localhost:8080}") String controlBaseUrl,
            @Value("${riskflow.event-ingest.service-assertion:}") String serviceAssertion,
            @Value("${riskflow.event-ingest.timeout-ms:1000}") long timeoutMillis) {
        this.objectMapper = objectMapper;
        this.timeout = Duration.ofMillis(Math.max(1, timeoutMillis));
        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        this.baseUrl = stripTrailingSlash(controlBaseUrl) + "/internal/v1/event-ingest";
        this.serviceAssertion = serviceAssertion;
    }

    @Override
    public EventIngestReceipt record(EventIngestCommand command) {
        return post(baseUrl, command);
    }

    @Override
    public EventIngestReceipt find(CredentialScope scope, String eventId) {
        String url =
                baseUrl
                        + "/"
                        + encode(eventId)
                        + "?tenantId="
                        + encode(scope.tenantId())
                        + "&workspaceId="
                        + encode(scope.workspaceId())
                        + "&appId="
                        + encode(scope.appId())
                        + "&environmentId="
                        + encode(scope.environmentId());
        return exchange(HttpRequest.newBuilder(URI.create(url)).GET().build());
    }

    @Override
    public EventIngestReceipt replay(EventIngestCommand command) {
        return post(baseUrl + "/replay", command);
    }

    private EventIngestReceipt post(String url, EventIngestCommand command) {
        try {
            return exchange(
                    HttpRequest.newBuilder(URI.create(url))
                            .header("Content-Type", "application/json")
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            objectMapper.writeValueAsString(command)))
                            .build());
        } catch (EventIngestConflictException
                | EventIngestNotFoundException
                | QuotaExceededException known) {
            throw known;
        } catch (Exception failure) {
            throw new IllegalStateException("event ingest command cannot be serialized", failure);
        }
    }

    private EventIngestReceipt exchange(HttpRequest request) {
        if (serviceAssertion == null || serviceAssertion.length() < 32) {
            throw new IllegalStateException("internal event ingest assertion is not configured");
        }
        HttpRequest.Builder trustedRequestBuilder =
                HttpRequest.newBuilder(request.uri())
                        .timeout(timeout)
                        .header("X-RiskFlow-Service-Assertion", serviceAssertion)
                        .method(
                                request.method(),
                                request.bodyPublisher()
                                        .orElse(HttpRequest.BodyPublishers.noBody()));
        request.headers()
                .map()
                .forEach(
                        (name, values) ->
                                values.forEach(value -> trustedRequestBuilder.header(name, value)));
        HttpRequest trustedRequest = trustedRequestBuilder.build();
        try {
            HttpResponse<String> response =
                    httpClient.send(trustedRequest, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 404) throw new EventIngestNotFoundException();
            if (response.statusCode() == 409) throw new EventIngestConflictException();
            if (response.statusCode() == 429) {
                var body = objectMapper.readTree(response.body());
                throw new QuotaExceededException(
                        body.path("metricCode").asText("event.ingested"),
                        body.path("policy").asText("HARD"),
                        body.path("used").asLong(),
                        body.path("limit").asLong(),
                        body.path("retryAfterSeconds").asLong(60));
            }
            if (response.statusCode() != 200) {
                throw new IllegalStateException(
                        "event ingest gateway returned HTTP " + response.statusCode());
            }
            return objectMapper.readValue(response.body(), EventIngestReceipt.class);
        } catch (EventIngestConflictException
                | EventIngestNotFoundException
                | QuotaExceededException known) {
            throw known;
        } catch (Exception failure) {
            if (failure instanceof InterruptedException) Thread.currentThread().interrupt();
            throw new IllegalStateException("event ingest gateway is unavailable", failure);
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String stripTrailingSlash(String value) {
        return value != null && value.endsWith("/")
                ? value.substring(0, value.length() - 1)
                : value;
    }
}
