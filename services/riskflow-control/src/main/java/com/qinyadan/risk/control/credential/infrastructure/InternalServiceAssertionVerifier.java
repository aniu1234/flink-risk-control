package com.qinyadan.risk.control.credential.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@Component
public class InternalServiceAssertionVerifier {
    private final byte[] expectedAssertion;

    public InternalServiceAssertionVerifier(
            @Value("${riskflow.security.internal-service-assertion:}") String configuredAssertion) {
        this.expectedAssertion = configuredAssertion == null
                ? new byte[0] : configuredAssertion.getBytes(StandardCharsets.UTF_8);
    }

    public boolean isTrusted(String assertion) {
        return expectedAssertion.length >= 32 && assertion != null && !assertion.isBlank()
                && MessageDigest.isEqual(expectedAssertion, assertion.getBytes(StandardCharsets.UTF_8));
    }
}
