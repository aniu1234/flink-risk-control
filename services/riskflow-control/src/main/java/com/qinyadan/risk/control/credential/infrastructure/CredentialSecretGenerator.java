package com.qinyadan.risk.control.credential.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

@Component
public class CredentialSecretGenerator {
    private final SecureRandom secureRandom = new SecureRandom();

    public GeneratedSecret generate() {
        String keyId = "rfk_" + randomToken(12);
        String secret = randomToken(32);
        return new GeneratedSecret(keyId, secret, hash(secret));
    }

    public String credentialId() {
        return "cred_" + randomToken(18).substring(0, 21);
    }

    public String rotationId() {
        return "rot_" + randomToken(18).substring(0, 22);
    }

    public String hash(String value) {
        try {
            byte[] digest =
                    MessageDigest.getInstance("SHA-256")
                            .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private String randomToken(int bytes) {
        byte[] value = new byte[bytes];
        secureRandom.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    public record GeneratedSecret(String keyId, String secret, String secretHash) {}
}
