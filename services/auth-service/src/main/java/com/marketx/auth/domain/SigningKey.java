package com.marketx.auth.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** RSA key pair used to sign JWTs. Created on first start so no key files need to be managed. */
@Entity
@Table(name = "signing_keys")
@Getter
@Setter
@NoArgsConstructor
public class SigningKey {
    @Id
    @Column(length = 36)
    private String kid;

    @Column(name = "public_key", nullable = false, columnDefinition = "TEXT")
    private String publicKey;

    @Column(name = "private_key", nullable = false, columnDefinition = "TEXT")
    private String privateKey;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
