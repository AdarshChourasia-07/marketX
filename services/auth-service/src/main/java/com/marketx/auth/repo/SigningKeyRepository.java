package com.marketx.auth.repo;

import com.marketx.auth.domain.SigningKey;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SigningKeyRepository extends JpaRepository<SigningKey, String> {
    Optional<SigningKey> findFirstByOrderByCreatedAtDesc();
}
