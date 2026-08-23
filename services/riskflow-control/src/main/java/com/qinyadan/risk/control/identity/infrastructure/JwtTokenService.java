package com.qinyadan.risk.control.identity.infrastructure;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.qinyadan.risk.platform.id.RiskIds;
import java.nio.charset.StandardCharsets;
import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {
    private static final String ISSUER = "riskflow-control";
    public static final String TENANT_ACTOR = "TENANT";
    public static final String PLATFORM_ACTOR = "PLATFORM";

    private final byte[] secret;

    public JwtTokenService(@Value("${riskflow.security.jwt-secret:}") String configuredSecret) {
        if (configuredSecret == null || configuredSecret.isBlank()) {
            throw new IllegalStateException("RISKFLOW_JWT_SECRET must be configured");
        }
        byte[] secretBytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
        if (secretBytes.length < 32) {
            throw new IllegalStateException("RISKFLOW_JWT_SECRET must contain at least 32 bytes");
        }
        this.secret = secretBytes;
    }

    public IssuedToken issue(
            String userId,
            String memberId,
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            long expiresInSeconds) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(expiresInSeconds);
        String jti = RiskIds.tokenJti();
        JWTClaimsSet claims =
                new JWTClaimsSet.Builder()
                        .issuer(ISSUER)
                        .subject(userId)
                        .jwtID(jti)
                        .issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(expiresAt))
                        .claim("actor_type", TENANT_ACTOR)
                        .claim("member_id", memberId)
                        .claim("tenant_id", tenantId)
                        .claim("workspace_id", workspaceId)
                        .claim("app_id", appId)
                        .claim("environment", environment)
                        .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secret));
            return new IssuedToken(jwt.serialize(), jti, issuedAt, expiresAt);
        } catch (JOSEException e) {
            throw new IllegalStateException("failed to sign access token", e);
        }
    }

    public IssuedToken issuePlatform(String userId, String memberId, long expiresInSeconds) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(expiresInSeconds);
        String jti = RiskIds.tokenJti();
        JWTClaimsSet claims =
                new JWTClaimsSet.Builder()
                        .issuer(ISSUER)
                        .subject(userId)
                        .jwtID(jti)
                        .issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(expiresAt))
                        .claim("actor_type", PLATFORM_ACTOR)
                        .claim("member_id", memberId)
                        .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secret));
            return new IssuedToken(jwt.serialize(), jti, issuedAt, expiresAt);
        } catch (JOSEException e) {
            throw new IllegalStateException("failed to sign platform access token", e);
        }
    }

    public VerifiedToken verify(String serializedToken) {
        try {
            SignedJWT jwt = SignedJWT.parse(serializedToken);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())
                    || !jwt.verify(new MACVerifier(secret))) {
                throw new IllegalArgumentException("access token signature is invalid");
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (!ISSUER.equals(claims.getIssuer())
                    || claims.getExpirationTime() == null
                    || claims.getExpirationTime().before(new Date())) {
                throw new IllegalArgumentException("access token is expired or issuer is invalid");
            }
            String actorType = claims.getStringClaim("actor_type");
            if (!TENANT_ACTOR.equals(actorType) && !PLATFORM_ACTOR.equals(actorType)) {
                throw new IllegalArgumentException("access token actor type is invalid");
            }
            return new VerifiedToken(
                    claims.getSubject(),
                    claims.getJWTID(),
                    actorType,
                    claims.getStringClaim("member_id"),
                    claims.getStringClaim("tenant_id"),
                    claims.getStringClaim("workspace_id"),
                    claims.getStringClaim("app_id"),
                    claims.getStringClaim("environment"),
                    claims.getExpirationTime().toInstant());
        } catch (ParseException | JOSEException e) {
            throw new IllegalArgumentException("access token is malformed", e);
        }
    }

    public IssuedToken issueInvitation(
            String memberId, String tenantId, String email, long expiresInSeconds) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(expiresInSeconds);
        String jti = RiskIds.tokenJti();
        JWTClaimsSet claims =
                new JWTClaimsSet.Builder()
                        .issuer(ISSUER)
                        .subject(memberId)
                        .jwtID(jti)
                        .issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(expiresAt))
                        .claim("token_type", "INVITATION")
                        .claim("tenant_id", tenantId)
                        .claim("email", email)
                        .build();
        try {
            SignedJWT jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
            jwt.sign(new MACSigner(secret));
            return new IssuedToken(jwt.serialize(), jti, issuedAt, expiresAt);
        } catch (JOSEException e) {
            throw new IllegalStateException("failed to sign invitation token", e);
        }
    }

    public VerifiedInvitation verifyInvitation(String serializedToken) {
        try {
            SignedJWT jwt = SignedJWT.parse(serializedToken);
            if (!JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm())
                    || !jwt.verify(new MACVerifier(secret))) {
                throw new IllegalArgumentException("invitation token signature is invalid");
            }
            JWTClaimsSet claims = jwt.getJWTClaimsSet();
            if (!ISSUER.equals(claims.getIssuer())
                    || !"INVITATION".equals(claims.getStringClaim("token_type"))
                    || claims.getExpirationTime() == null
                    || claims.getExpirationTime().before(new Date())) {
                throw new IllegalArgumentException("invitation token is expired or invalid");
            }
            return new VerifiedInvitation(
                    claims.getSubject(),
                    claims.getJWTID(),
                    claims.getStringClaim("tenant_id"),
                    claims.getStringClaim("email"),
                    claims.getExpirationTime().toInstant());
        } catch (ParseException | JOSEException e) {
            throw new IllegalArgumentException("invitation token is malformed", e);
        }
    }

    public record IssuedToken(String value, String jti, Instant issuedAt, Instant expiresAt) {}

    public record VerifiedToken(
            String userId,
            String jti,
            String actorType,
            String memberId,
            String tenantId,
            String workspaceId,
            String appId,
            String environment,
            Instant expiresAt) {}

    public record VerifiedInvitation(
            String memberId, String jti, String tenantId, String email, Instant expiresAt) {}
}
