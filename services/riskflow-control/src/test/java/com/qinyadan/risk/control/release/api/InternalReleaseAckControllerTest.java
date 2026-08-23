package com.qinyadan.risk.control.release.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.qinyadan.risk.contracts.release.RuntimeAck;
import com.qinyadan.risk.control.credential.infrastructure.InternalServiceAssertionVerifier;
import com.qinyadan.risk.control.release.api.ReleaseViews.ReleaseView;
import com.qinyadan.risk.control.release.application.ReleaseApplicationService;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

class InternalReleaseAckControllerTest {
    private static final String ASSERTION = "internal-assertion-at-least-32-bytes";
    private final ReleaseApplicationService service = mock(ReleaseApplicationService.class);
    private final InternalReleaseAckController controller =
            new InternalReleaseAckController(
                    service, new InternalServiceAssertionVerifier(ASSERTION));

    @Test
    void rejectsUntrustedRuntimeBeforeCallingApplicationService() {
        ResponseEntity<ReleaseView> response =
                controller.acknowledge("spoofed", "request-1", "trace-1", ack());

        assertEquals(401, response.getStatusCode().value());
        verify(service, never())
                .acknowledge(any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void passesExactContractScopeFromTrustedRuntime() {
        when(service.acknowledge(
                        eq("tenant-1"),
                        eq("workspace-1"),
                        eq("app-1"),
                        eq("prod"),
                        eq("release-1"),
                        any(ReleaseAckRequest.class),
                        eq("request-1"),
                        eq("trace-1")))
                .thenReturn(null);

        ResponseEntity<ReleaseView> response =
                controller.acknowledge(ASSERTION, "request-1", "trace-1", ack());

        assertEquals(200, response.getStatusCode().value());
    }

    private static RuntimeAck ack() {
        return new RuntimeAck(
                "release-1",
                "tenant-1",
                "workspace-1",
                "app-1",
                "prod",
                "FLINK",
                "flink-1",
                "READY",
                "READY",
                "v1",
                null);
    }
}
