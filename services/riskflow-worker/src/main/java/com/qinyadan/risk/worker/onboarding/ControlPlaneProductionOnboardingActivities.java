package com.qinyadan.risk.worker.onboarding;

import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingActivities;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingActivityResult;
import com.qinyadan.risk.contracts.onboarding.ProductionOnboardingCommand;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name = "riskflow.worker.production-onboarding.enabled", havingValue = "true")
public class ControlPlaneProductionOnboardingActivities implements ProductionOnboardingActivities {
    private static final String ASSERTION_HEADER = "X-RiskFlow-Service-Assertion";
    private final RestClient restClient;
    private final String assertion;

    public ControlPlaneProductionOnboardingActivities(
            RestClient.Builder builder,
            @Value(
                            "${riskflow.worker.production-onboarding.control-base-url:http://127.0.0.1:8080}")
                    String controlBaseUrl,
            @Value("${riskflow.worker.production-onboarding.internal-service-assertion:}")
                    String assertion,
            @Value("${riskflow.worker.production-onboarding.connect-timeout-ms:2000}")
                    long connectTimeoutMs,
            @Value("${riskflow.worker.production-onboarding.read-timeout-ms:10000}")
                    long readTimeoutMs) {
        HttpClient httpClient =
                HttpClient.newBuilder().connectTimeout(Duration.ofMillis(connectTimeoutMs)).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeoutMs));
        this.restClient = builder.baseUrl(controlBaseUrl).requestFactory(requestFactory).build();
        this.assertion = assertion;
    }

    @Override
    public ProductionOnboardingActivityResult execute(
            ProductionOnboardingCommand command, String stepCode) {
        return restClient
                .post()
                .uri(
                        "/internal/v1/production-onboardings/{taskId}/steps/{stepCode}/execute",
                        command.taskId(),
                        stepCode)
                .header(ASSERTION_HEADER, assertion)
                .body(command)
                .retrieve()
                .body(ProductionOnboardingActivityResult.class);
    }

    @Override
    public void compensate(ProductionOnboardingCommand command, String stepCode, String reason) {
        restClient
                .post()
                .uri(
                        "/internal/v1/production-onboardings/{taskId}/steps/{stepCode}/compensate",
                        command.taskId(),
                        stepCode)
                .header(ASSERTION_HEADER, assertion)
                .body(Map.of("command", command, "reason", reason))
                .retrieve()
                .toBodilessEntity();
    }

    @Override
    public void fail(ProductionOnboardingCommand command, String reason) {
        restClient
                .post()
                .uri("/internal/v1/production-onboardings/{taskId}/fail", command.taskId())
                .header(ASSERTION_HEADER, assertion)
                .body(Map.of("command", command, "reason", reason))
                .retrieve()
                .toBodilessEntity();
    }
}
