package com.qinyadan.risk.online.infrastructure;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.online.application.DecisionFactPublisher;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class HttpDecisionFactPublisher implements DecisionFactPublisher {
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final URI publishUri;
    private final String serviceAssertion;
    private final Duration timeout;

    public HttpDecisionFactPublisher(
            ObjectMapper objectMapper,
            @Value("${riskflow.control-base-url:http://localhost:8080}") String controlBaseUrl,
            @Value("${riskflow.decision-fact.service-assertion:}") String serviceAssertion,
            @Value("${riskflow.decision-fact.timeout-ms:1000}") long timeoutMillis) {
        this.objectMapper = objectMapper;
        this.timeout = Duration.ofMillis(Math.max(1, timeoutMillis));
        this.httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
        this.publishUri =
                URI.create(stripTrailingSlash(controlBaseUrl) + "/internal/v1/decision-facts");
        this.serviceAssertion = serviceAssertion;
    }

    @Override
    public void publish(DecisionFact fact) {
        if (serviceAssertion == null || serviceAssertion.length() < 32) {
            throw new IllegalStateException("internal decision fact assertion is not configured");
        }
        try {
            HttpRequest request =
                    HttpRequest.newBuilder(publishUri)
                            .timeout(timeout)
                            .header("Content-Type", "application/json")
                            .header("X-RiskFlow-Service-Assertion", serviceAssertion)
                            .POST(
                                    HttpRequest.BodyPublishers.ofString(
                                            objectMapper.writeValueAsString(fact)))
                            .build();
            HttpResponse<Void> response =
                    httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            if (response.statusCode() != 200 && response.statusCode() != 202) {
                throw new IllegalStateException(
                        "decision fact publisher returned HTTP " + response.statusCode());
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(
                    "decision fact publication was interrupted", interrupted);
        } catch (Exception failure) {
            if (failure instanceof IllegalStateException state) throw state;
            throw new IllegalStateException("decision fact publisher is unavailable", failure);
        }
    }

    private static String stripTrailingSlash(String value) {
        return value != null && value.endsWith("/")
                ? value.substring(0, value.length() - 1)
                : value;
    }
}
