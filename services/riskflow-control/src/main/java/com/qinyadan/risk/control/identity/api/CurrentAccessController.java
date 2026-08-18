package com.qinyadan.risk.control.identity.api;

import com.qinyadan.risk.control.identity.application.CurrentAccessApplicationService;
import com.qinyadan.risk.platform.context.TenantContext;
import com.qinyadan.risk.platform.context.TenantContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/access")
@RequiredArgsConstructor
public class CurrentAccessController {
    private final CurrentAccessApplicationService currentAccessApplicationService;

    @GetMapping
    public ResponseEntity<CurrentAccessView> get() {
        TenantContext context = TenantContextHolder.get();
        if (context == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        return ResponseEntity.ok(currentAccessApplicationService.get(context));
    }
}
