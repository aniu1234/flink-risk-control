package com.qinyadan.risk.control.strategy.application;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.qinyadan.risk.control.strategy.api.RuleDiagnosticRequest;
import com.qinyadan.risk.control.strategy.api.RuleDiagnosticView;
import com.qinyadan.risk.control.tenant.application.ApplicationApplicationService;
import com.qinyadan.risk.control.tenant.application.EnvironmentApplicationService;
import com.qinyadan.risk.control.tenant.application.WorkspaceApplicationService;
import com.qinyadan.risk.kernel.compiler.AviatorRuleCompiler;
import com.qinyadan.risk.kernel.compiler.CompiledRule;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class RuleDiagnosticApplicationService {
    private static final int MAX_EXPRESSION_LENGTH = 8_192;
    private static final int MAX_SAMPLE_LENGTH = 65_536;
    private final WorkspaceApplicationService workspaceService;
    private final ApplicationApplicationService applicationService;
    private final EnvironmentApplicationService environmentService;
    private final ObjectMapper objectMapper;
    private final AviatorRuleCompiler compiler = new AviatorRuleCompiler();

    public RuleDiagnosticApplicationService(
            WorkspaceApplicationService workspaceService,
            ApplicationApplicationService applicationService,
            EnvironmentApplicationService environmentService,
            ObjectMapper objectMapper) {
        this.workspaceService = workspaceService;
        this.applicationService = applicationService;
        this.environmentService = environmentService;
        this.objectMapper = objectMapper;
    }

    public RuleDiagnosticView diagnose(
            String tenantId,
            String workspaceId,
            String appId,
            String environmentId,
            RuleDiagnosticRequest request) {
        workspaceService.get(tenantId, workspaceId);
        applicationService.get(tenantId, workspaceId, appId);
        environmentService.get(tenantId, workspaceId, appId, environmentId);
        String expression = request == null ? null : request.expression();
        if (expression == null || expression.isBlank())
            return failed("RULE_EXPRESSION_REQUIRED", "表达式不能为空", 0);
        if (expression.length() > MAX_EXPRESSION_LENGTH)
            return failed("RULE_EXPRESSION_TOO_LARGE", "表达式长度不能超过 8192 字符", 0);
        long started = System.nanoTime();
        try {
            CompiledRule compiled = compiler.compile("console-diagnostic", expression);
            Boolean matched = null;
            if (request.sampleJson() != null && !request.sampleJson().isBlank()) {
                if (request.sampleJson().length() > MAX_SAMPLE_LENGTH) {
                    return failed("RULE_SAMPLE_TOO_LARGE", "测试样本不能超过 64KB", elapsed(started));
                }
                Map<String, Object> sample =
                        objectMapper.readValue(request.sampleJson(), new TypeReference<>() {});
                matched = compiled.matches(sample);
            }
            return new RuleDiagnosticView(true, matched, elapsed(started), null, null);
        } catch (Exception failure) {
            String message = rootMessage(failure);
            return failed(
                    "RULE_COMPILATION_FAILED",
                    message == null ? "表达式编译失败" : message,
                    elapsed(started));
        }
    }

    private static RuleDiagnosticView failed(String code, String message, long durationMicros) {
        return new RuleDiagnosticView(false, null, durationMicros, code, message);
    }

    private static long elapsed(long started) {
        return (System.nanoTime() - started) / 1_000;
    }

    private static String rootMessage(Throwable failure) {
        Throwable current = failure;
        while (current.getCause() != null) current = current.getCause();
        return current.getMessage();
    }
}
