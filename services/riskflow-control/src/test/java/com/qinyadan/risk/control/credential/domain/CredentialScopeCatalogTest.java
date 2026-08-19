package com.qinyadan.risk.control.credential.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class CredentialScopeCatalogTest {
    @Test
    void acceptsSupportedScopesAndNormalizesDuplicates() {
        assertEquals(
                List.of("decision.evaluate", "event.ingest", "event.replay"),
                CredentialScopeCatalog.requireAllowed(
                        List.of(
                                " event.replay ",
                                "decision.evaluate",
                                "event.ingest",
                                "event.replay")));
    }

    @Test
    void rejectsUnknownScope() {
        IllegalArgumentException error =
                assertThrows(
                        IllegalArgumentException.class,
                        () ->
                                CredentialScopeCatalog.requireAllowed(
                                        List.of("decision.evaluate", "invalid:scope")));

        assertTrue(error.getMessage().contains("invalid:scope"));
    }

    @Test
    void rejectsEmptyScopeSet() {
        assertThrows(
                IllegalArgumentException.class,
                () -> CredentialScopeCatalog.requireAllowed(List.of(" ", "")));
    }
}
