package com.qinyadan.risk.online.api;

import com.qinyadan.risk.contracts.decision.DecisionRequest;
import com.qinyadan.risk.contracts.decision.DecisionResponse;
import com.qinyadan.risk.online.application.DecisionApplicationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/decisions")
public class DecisionController {
    private final DecisionApplicationService decisionApplicationService;

    public DecisionController(DecisionApplicationService decisionApplicationService) {
        this.decisionApplicationService = decisionApplicationService;
    }

    @PostMapping
    public DecisionResponse decide(@RequestBody DecisionRequest request) {
        return decisionApplicationService.decide(request);
    }
}
