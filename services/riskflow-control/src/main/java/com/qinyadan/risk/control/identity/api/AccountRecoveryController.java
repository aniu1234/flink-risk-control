package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.AccountRecoveryApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth/account-recovery")
@RequiredArgsConstructor
public class AccountRecoveryController {
    private final AccountRecoveryApplicationService service;

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void complete(@RequestBody CompleteAccountRecoveryRequest request,
                         @RequestHeader(value = "X-Request-ID", required = false) String requestId,
                         @RequestHeader(value = "X-Trace-ID", required = false) String traceId) {
        service.complete(request, requestId, traceId);
    }
}
