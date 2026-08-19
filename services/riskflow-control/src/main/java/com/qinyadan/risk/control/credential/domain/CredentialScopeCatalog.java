package com.qinyadan.risk.control.credential.domain;

import java.util.List;
import java.util.Set;

public final class CredentialScopeCatalog {
    public static final String DECISION_EVALUATE = "decision.evaluate";
    public static final String EVENT_INGEST = "event.ingest";
    public static final String EVENT_REPLAY = "event.replay";

    private static final Set<String> ALLOWED_SCOPES =
            Set.of(DECISION_EVALUATE, EVENT_INGEST, EVENT_REPLAY);

    private CredentialScopeCatalog() {}

    public static List<String> requireAllowed(List<String> scopes) {
        if (scopes == null || scopes.isEmpty()) {
            throw new IllegalArgumentException("credential scopes must not be empty");
        }
        List<String> normalized =
                scopes.stream()
                        .filter(scope -> scope != null && !scope.isBlank())
                        .map(String::trim)
                        .distinct()
                        .sorted()
                        .toList();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("credential scopes must not be empty");
        }
        List<String> unsupported =
                normalized.stream().filter(scope -> !ALLOWED_SCOPES.contains(scope)).toList();
        if (!unsupported.isEmpty()) {
            throw new IllegalArgumentException("unsupported credential scopes: " + unsupported);
        }
        return normalized;
    }
}
