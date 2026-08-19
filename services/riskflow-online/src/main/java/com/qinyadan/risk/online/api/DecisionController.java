package com.qinyadan.risk.online.api;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.contracts.decision.DecisionResponse;
import com.qinyadan.risk.online.application.DecisionApplicationService;
import com.qinyadan.risk.online.application.DecisionAuthenticationService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/openapi/v1/decisions")
public class DecisionController {
    private final DecisionApplicationService decisionApplicationService;
    private final DecisionAuthenticationService authenticationService;

    @PostMapping("/evaluate")
    public DecisionResponse decide(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody DecisionRequest request) {
        return decisionApplicationService.decide(
                authenticationService.authenticate(authorization, request));
    }
}
