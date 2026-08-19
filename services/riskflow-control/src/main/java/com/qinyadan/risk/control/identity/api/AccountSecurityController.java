package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.AccountSessionApplicationService;
import com.qinyadan.risk.control.identity.infrastructure.StepUpInterceptor;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/account/security/sessions")
@RequiredArgsConstructor
public class AccountSecurityController {
    private final AccountSessionApplicationService service;

    @GetMapping
    public List<AccountSessionView> list(HttpServletRequest request) {
        return service.list(TenantContextHolder.get(),
                (String) request.getAttribute(StepUpInterceptor.SESSION_ATTRIBUTE));
    }

    @DeleteMapping("/{sessionId}")
    public ResponseEntity<Void> revoke(@PathVariable String sessionId,
                                       @RequestBody(required = false) RevokeAccountSessionRequest body,
                                       @RequestHeader(value = "X-Request-ID", required = false) String requestId,
                                       @RequestHeader(value = "X-Trace-ID", required = false) String traceId,
                                       HttpServletRequest request) {
        service.revoke(TenantContextHolder.get(),
                (String) request.getAttribute(StepUpInterceptor.SESSION_ATTRIBUTE), sessionId,
                body == null ? null : body.reason(), requestId, traceId);
        return ResponseEntity.noContent().build();
    }
}
