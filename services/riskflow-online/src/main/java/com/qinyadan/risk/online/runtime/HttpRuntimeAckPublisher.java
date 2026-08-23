package com.qinyadan.risk.online.runtime;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.config.distributor.RuntimeAckPublisher;
import com.qinyadan.risk.contracts.release.RuntimeAck;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class HttpRuntimeAckPublisher implements RuntimeAckPublisher {
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final String controlBaseUrl;
    private final String serviceAssertion;

    public HttpRuntimeAckPublisher(
            ObjectMapper objectMapper,
            @Value("${riskflow.control-base-url:http://localhost:8080}") String controlBaseUrl,
            @Value("${riskflow.runtime-ack.service-assertion:}") String serviceAssertion) {
        this.objectMapper = objectMapper;
        this.controlBaseUrl = controlBaseUrl;
        this.serviceAssertion = serviceAssertion;
    }

    @Override
    public void publish(RuntimeAck ack) throws Exception {
        String path = "/internal/v1/releases/acks";
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(controlBaseUrl + path))
                        .header("Content-Type", "application/json")
                        .header("X-RiskFlow-Service-Assertion", serviceAssertion)
                        .header(
                                "X-Request-Id",
                                ack.releaseId() + ":" + ack.instanceId() + ":" + ack.stage())
                        .POST(
                                HttpRequest.BodyPublishers.ofString(
                                        objectMapper.writeValueAsString(ack)))
                        .build();
        HttpResponse<String> response =
                httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 300)
            throw new IllegalStateException("control ACK rejected: " + response.statusCode());
    }
}
