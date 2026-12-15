package com.marketx.auth.service;

import com.marketx.auth.domain.SigningKey;
import com.marketx.auth.repo.SigningKeyRepository;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/**
 * Holds the RSA key pair that signs access tokens (RS256).
 * Only this service has the private key; the gateway and notification service
 * fetch the public key from /api/v1/auth/.well-known/jwks.json.
 */
@Service
public class KeyService {

    private static final Logger log = LoggerFactory.getLogger(KeyService.class);

    private final SigningKeyRepository repository;
    private RSAKey rsaKey;
    private RSASSASigner signer;

    public KeyService(SigningKeyRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    void init() throws Exception {
        SigningKey stored = repository.findFirstByOrderByCreatedAtDesc().orElseGet(this::generate);
        KeyFactory factory = KeyFactory.getInstance("RSA");
        RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(
                new X509EncodedKeySpec(Base64.getDecoder().decode(stored.getPublicKey())));
        RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(
                new PKCS8EncodedKeySpec(Base64.getDecoder().decode(stored.getPrivateKey())));
        rsaKey = new RSAKey.Builder(publicKey).privateKey(privateKey)
                .keyID(stored.getKid()).keyUse(KeyUse.SIGNATURE).algorithm(JWSAlgorithm.RS256).build();
        signer = new RSASSASigner(privateKey);
    }

    private SigningKey generate() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            KeyPair pair = generator.generateKeyPair();
            SigningKey key = new SigningKey();
            key.setKid(UUID.randomUUID().toString());
            key.setPublicKey(Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
            key.setPrivateKey(Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded()));
            key.setCreatedAt(Instant.now());
            log.info("Generated new JWT signing key {}", key.getKid());
            return repository.save(key);
        } catch (Exception e) {
            throw new IllegalStateException("Cannot generate RSA key", e);
        }
    }

    public RSASSASigner signer() { return signer; }

    public String keyId() { return rsaKey.getKeyID(); }

    /** Public keys only. */
    public Map<String, Object> jwks() {
        return new JWKSet(rsaKey.toPublicJWK()).toJSONObject();
    }
}
