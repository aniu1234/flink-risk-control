package com.qinyadan.risk.control.decision.api;

import com.qinyadan.risk.contracts.decision.DecisionFact;
import com.qinyadan.risk.contracts.decision.DecisionFactPublishReceipt;
import com.qinyadan.risk.control.credential.infrastructure.InternalServiceAssertionVerifier;
import com.qinyadan.risk.control.decision.application.DecisionFactConflictException;
import com.qinyadan.risk.control.decision.application.DecisionFactOutboxApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/internal/v1/decision-facts")
public class InternalDecisionFactController {
    private final DecisionFactOutboxApplicationService applicationService;
    private final InternalServiceAssertionVerifier serviceAssertionVerifier;

    @PostMapping
    public ResponseEntity<DecisionFactPublishReceipt> publish(
            @RequestHeader(value = "X-RiskFlow-Service-Assertion", required = false)
                    String assertion,
            @RequestBody DecisionFact fact) {
        if (!serviceAssertionVerifier.isTrusted(assertion)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        DecisionFactPublishReceipt receipt = applicationService.publish(fact);
        return ResponseEntity.status(receipt.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED)
                .body(receipt);
    }

    @ExceptionHandler(DecisionFactConflictException.class)
    public ResponseEntity<Void> conflict() {
        return ResponseEntity.status(HttpStatus.CONFLICT).build();
    }
}
