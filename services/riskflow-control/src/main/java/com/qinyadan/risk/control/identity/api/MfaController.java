package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.MfaApplicationService;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/account/mfa")
@RequiredArgsConstructor
public class MfaController {
    private final MfaApplicationService service;

    @GetMapping("/status")
    public MfaStatusView status() {
        return service.status(TenantContextHolder.get());
    }

    @PostMapping("/totp/enrollments")
    @ResponseStatus(HttpStatus.CREATED)
    public TotpEnrollmentView enroll(
            @RequestParam(required = false) String factorName,
            @RequestHeader("X-Request-ID") String requestId,
            @RequestHeader(value = "X-Trace-ID", required = false) String traceId) {
        return service.enrollTotp(TenantContextHolder.get(), factorName, requestId, traceId);
    }

    @PostMapping("/totp/enrollments/{factorId}/activate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void activate(@PathVariable String factorId, @RequestBody VerifyTotpRequest request) {
        service.activateTotp(TenantContextHolder.get(), factorId, request.code());
    }

    @PostMapping("/step-up-grants")
    public StepUpGrantView stepUp(
            @RequestBody CreateStepUpGrantRequest request,
            HttpServletRequest servletRequest,
            @RequestHeader("X-Request-ID") String requestId,
            @RequestHeader(value = "X-Trace-ID", required = false) String traceId) {
        return service.createStepUp(
                TenantContextHolder.get(),
                (String) servletRequest.getAttribute("riskflow.identitySessionId"),
                request.action(),
                request.code(),
                requestId,
                traceId);
    }
}
