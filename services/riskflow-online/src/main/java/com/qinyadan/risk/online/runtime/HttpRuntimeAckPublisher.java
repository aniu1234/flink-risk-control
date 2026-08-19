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

    public HttpRuntimeAckPublisher(
            ObjectMapper objectMapper,
            @Value("${riskflow.control-base-url:http://localhost:8080}") String controlBaseUrl) {
        this.objectMapper = objectMapper;
        this.controlBaseUrl = controlBaseUrl;
    }

    @Override
    public void publish(RuntimeAck ack) throws Exception {
        String path =
                "/api/v1/tenants/"
                        + ack.tenantId()
                        + "/workspaces/"
                        + ack.workspaceId()
                        + "/apps/"
                        + ack.appId()
                        + "/environments/"
                        + ack.environmentId()
                        + "/releases/"
                        + ack.releaseId()
                        + "/ack";
        HttpRequest request =
                HttpRequest.newBuilder(URI.create(controlBaseUrl + path))
                        .header("Content-Type", "application/json")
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
