package com.qinyadan.risk.control.identity.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TrustedIdentityExchangeVerifier {
    private final byte[] expectedAssertion;

    public TrustedIdentityExchangeVerifier(
            @Value(
                            "${riskflow.security.identity-exchange-secret:7H9kL2mX5nQ8vR3yW6bF1cG4pS0tZ9eA2}")
                    String configuredSecret) {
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
