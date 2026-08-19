package com.qinyadan.risk.worker.lifecycle;

import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleActivities;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleActivityResult;
import com.qinyadan.risk.contracts.lifecycle.TenantLifecycleCommand;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name = "riskflow.worker.tenant-lifecycle.enabled", havingValue = "true")
public class ControlPlaneTenantLifecycleActivities implements TenantLifecycleActivities {
    private static final String ASSERTION_HEADER = "X-RiskFlow-Service-Assertion";
    private final RestClient restClient;
    private final String assertion;

    public ControlPlaneTenantLifecycleActivities(
            RestClient.Builder builder,
            @Value("${riskflow.worker.tenant-lifecycle.control-base-url:http://127.0.0.1:8080}")
                    String controlBaseUrl,
            @Value("${riskflow.worker.tenant-lifecycle.internal-service-assertion:}")
                    String assertion,
            @Value("${riskflow.worker.tenant-lifecycle.connect-timeout-ms:2000}")
                    long connectTimeoutMs,
            @Value("${riskflow.worker.tenant-lifecycle.read-timeout-ms:10000}")
                    long readTimeoutMs) {
        HttpClient httpClient =
                HttpClient.newBuilder().connectTimeout(Duration.ofMillis(connectTimeoutMs)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = builder.baseUrl(controlBaseUrl).requestFactory(requestFactory).build();
        this.assertion = assertion;
    }

    @Override
    public TenantLifecycleActivityResult execute(TenantLifecycleCommand command, String stepCode) {
        return restClient
                .post()
                .uri(
                        "/internal/v1/tenant-lifecycle-tasks/{taskId}/steps/{stepCode}/execute",
                        command.taskId(),
                        stepCode)
                .header(ASSERTION_HEADER, assertion)
                .body(command)
                .retrieve()
                .body(TenantLifecycleActivityResult.class);
    }

    @Override
    public void compensate(TenantLifecycleCommand command, String stepCode, String reason) {
        restClient
                .post()
                .uri(
                        uriBuilder ->
                                uriBuilder
                                        .path(
                                                "/internal/v1/tenant-lifecycle-tasks/{taskId}/steps/{stepCode}/compensate")
                                        .queryParam("reason", reason)
                                        .build(command.taskId(), stepCode))
                .header(ASSERTION_HEADER, assertion)
                .body(command)
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void fail(TenantLifecycleCommand command, String reason) {
        restClient
                .post()
                .uri(
                        uriBuilder ->
                                uriBuilder
                                        .path("/internal/v1/tenant-lifecycle-tasks/{taskId}/fail")
                                        .queryParam("reason", reason)
                                        .build(command.taskId()))
                .header(ASSERTION_HEADER, assertion)
                .body(command)
                .retrieve()
                .toBodilessEntity();
    }
}
