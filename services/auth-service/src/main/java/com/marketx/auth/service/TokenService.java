package com.marketx.auth.service;

import com.marketx.auth.domain.RefreshToken;
import com.marketx.auth.domain.User;
import com.marketx.auth.repo.RefreshTokenRepository;
import com.marketx.common.error.ApiException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Service
public class TokenService {

    public static final Duration ACCESS_TTL = Duration.ofMinutes(15);
    public static final Duration REFRESH_TTL = Duration.ofDays(7);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final KeyService keys;
    private final RefreshTokenRepository refreshTokens;

    public TokenService(KeyService keys, RefreshTokenRepository refreshTokens) {
        this.keys = keys;
        this.refreshTokens = refreshTokens;
    }

    public String accessToken(User user, String kycStatus) {
        Instant now = Instant.now();
        JWTClaimsSet claims = new JWTClaimsSet.Builder()
                .issuer("marketx-auth")
                .subject(String.valueOf(user.getId()))
                .jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plus(ACCESS_TTL)))
                .claim("roles", List.of(user.getRole()))
                .claim("kyc", kycStatus)
                .claim("name", user.getFullName())
                .claim("email", user.getEmail())
                .build();
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(keys.keyId()).type(JOSEObjectType.JWT).build();
        SignedJWT jwt = new SignedJWT(header, claims);
        try {
            jwt.sign(keys.signer());
        } catch (Exception e) {
            throw new IllegalStateException("Cannot sign token", e);
        }
        return jwt.serialize();
    }

    /** Creates a refresh token and returns the raw value (stored only as a hash). */
    @Transactional
    public String newRefreshToken(Long userId, String familyId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken token = new RefreshToken();
        token.setUserId(userId);
        token.setTokenHash(hash(raw));
        token.setFamilyId(familyId == null ? UUID.randomUUID().toString() : familyId);
        token.setCreatedAt(Instant.now());
        token.setExpiresAt(Instant.now().plus(REFRESH_TTL));
        refreshTokens.save(token);
        return raw;
    }

    /**
     * Validates and consumes a refresh token (rotation). If a token that was already
     * rotated is presented again, the whole family is revoked: it was probably stolen.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public RefreshToken consume(String raw) {
        if (raw == null || raw.isBlank()) {
            throw ApiException.unauthorized("REFRESH_TOKEN_INVALID", "Session expired, please log in again");
        }
        RefreshToken token = refreshTokens.findByTokenHash(hash(raw))
                .orElseThrow(() -> ApiException.unauthorized("REFRESH_TOKEN_INVALID", "Session expired, please log in again"));
        if (token.getRevokedAt() != null) {
            refreshTokens.revokeFamily(token.getFamilyId(), Instant.now());
            throw ApiException.unauthorized("REFRESH_TOKEN_INVALID", "Session expired, please log in again");
        }
        if (token.getExpiresAt().isBefore(Instant.now())) {
            throw ApiException.unauthorized("REFRESH_TOKEN_INVALID", "Session expired, please log in again");
        }
        token.setRevokedAt(Instant.now());
        return token;
    }

    @Transactional
    public void revoke(String raw) {
        if (raw == null) return;
        refreshTokens.findByTokenHash(hash(raw)).ifPresent(t -> {
            if (t.getRevokedAt() == null) t.setRevokedAt(Instant.now());
        });
    }

    @Transactional
    public void revokeAll(Long userId) {
        refreshTokens.revokeAllForUser(userId, Instant.now());
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
