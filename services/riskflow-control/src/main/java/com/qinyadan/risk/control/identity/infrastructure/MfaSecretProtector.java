package com.qinyadan.risk.control.identity.infrastructure;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class MfaSecretProtector {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PREFIX = "enc:v1:";
    private final String configuredKey;

    public MfaSecretProtector(
            @Value("${riskflow.security.mfa.encryption-key:}") String configuredKey) {
        this.configuredKey = configuredKey;
    }

    public String protect(String secret) {
        try {
            byte[] nonce = new byte[12];
            RANDOM.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key(), new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(secret.getBytes(StandardCharsets.UTF_8));
            byte[] value = new byte[nonce.length + encrypted.length];
            System.arraycopy(nonce, 0, value, 0, nonce.length);
            System.arraycopy(encrypted, 0, value, nonce.length, encrypted.length);
            return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(value);
        } catch (Exception exception) {
            throw new IllegalStateException("MFA secret encryption failed", exception);
        }
    }

    public String reveal(String reference) {
        if (reference == null || !reference.startsWith(PREFIX))
            throw new IllegalStateException("invalid MFA secret reference");
        try {
            byte[] value = Base64.getUrlDecoder().decode(reference.substring(PREFIX.length()));
            byte[] nonce = java.util.Arrays.copyOfRange(value, 0, 12);
            byte[] encrypted = java.util.Arrays.copyOfRange(value, 12, value.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, nonce));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
        } catch (Exception exception) {
            throw new IllegalStateException("MFA secret decryption failed", exception);
        }
    }

    private SecretKeySpec key() {
        if (configuredKey == null || configuredKey.isBlank()) {
            throw new IllegalStateException(
                    "riskflow.security.mfa.encryption-key must be configured");
        }
        byte[] decoded;
        try {
            decoded = Base64.getDecoder().decode(configuredKey);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("MFA encryption key must be Base64", exception);
        }
        if (decoded.length != 32)
            throw new IllegalStateException("MFA encryption key must contain 32 bytes");
        return new SecretKeySpec(decoded, "AES");
    }
}
