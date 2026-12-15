package com.marketx.auth.repo;

import com.marketx.auth.domain.LoginAttempt;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;

public interface LoginAttemptRepository extends JpaRepository<LoginAttempt, Long> {
    long countByEmailIgnoreCaseAndSuccessFalseAndAttemptedAtAfter(String email, Instant after);
}
