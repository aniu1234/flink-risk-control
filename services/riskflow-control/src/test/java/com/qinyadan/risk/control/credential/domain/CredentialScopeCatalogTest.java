package com.qinyadan.risk.control.credential.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CredentialScopeCatalogTest {
    @Test
    void acceptsSupportedScopesAndNormalizesDuplicates() {
        assertEquals(List.of("decision:write", "event:write"),
                CredentialScopeCatalog.requireAllowed(
                        List.of(" event:write ", "decision:write", "event:write")));
    }

    @Test
    void rejectsUnknownScope() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> CredentialScopeCatalog.requireAllowed(List.of("decision:write", "invalid:scope")));

        assertTrue(error.getMessage().contains("invalid:scope"));
    }

    @Test
    void rejectsEmptyScopeSet() {
        assertThrows(IllegalArgumentException.class,
                () -> CredentialScopeCatalog.requireAllowed(List.of(" ", "")));
    }
}
