package com.qinyadan.risk.online.api;

import com.qinyadan.risk.contracts.credential.CredentialScope;
import com.qinyadan.risk.contracts.event.EventEnvelope;
import com.qinyadan.risk.contracts.event.EventIngestReceipt;
import com.qinyadan.risk.online.application.EventAuthenticationService;
import com.qinyadan.risk.online.application.EventIngestApplicationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/openapi/v1/events")
public class EventIngestController {
    private final EventAuthenticationService authenticationService;
    private final EventIngestApplicationService applicationService;

    @PostMapping("/ingest")
    public ResponseEntity<EventIngestReceipt> ingest(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestBody EventEnvelope event) {
        authenticationService.authenticate(authorization, event, false);
        EventIngestReceipt receipt = applicationService.ingest(event);
        if ("INVALID".equals(receipt.validationStatus())) {
            return ResponseEntity.unprocessableEntity().body(receipt);
        }
        return ResponseEntity.status(receipt.duplicate() ? HttpStatus.OK : HttpStatus.ACCEPTED)
                .body(receipt);
    }

    @GetMapping("/{eventId}")
    public EventIngestReceipt find(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("eventId") String eventId) {
        CredentialScope scope = authenticationService.authorizeRead(authorization);
        return applicationService.find(scope, eventId);
    }

    @PostMapping("/{eventId}/replay")
    public ResponseEntity<EventIngestReceipt> replay(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @PathVariable("eventId") String eventId,
            @RequestBody EventEnvelope event) {
        authenticationService.authenticate(authorization, event, true);
        EventIngestReceipt receipt = applicationService.replay(eventId, event);
        return ResponseEntity.status(
                        "INVALID".equals(receipt.validationStatus())
                                ? HttpStatus.UNPROCESSABLE_ENTITY
                                : HttpStatus.ACCEPTED)
                .body(receipt);
    }
}
