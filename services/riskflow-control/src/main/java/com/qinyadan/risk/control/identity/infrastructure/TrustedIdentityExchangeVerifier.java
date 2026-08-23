package com.qinyadan.risk.control.identity.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TrustedIdentityExchangeVerifier {
    private final byte[] expectedAssertion;

    public TrustedIdentityExchangeVerifier(
            @Value("${riskflow.security.identity-exchange-secret:}") String configuredSecret) {
        this.expectedAssertion =
                configuredSecret == null
                        ? new byte[0]
                        : configuredSecret.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isTrusted(String assertion) {
        if (expectedAssertion.length < 32 || assertion == null || assertion.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(expectedAssertion, assertion.getBytes(StandardCharsets.UTF_8));
    }
}
