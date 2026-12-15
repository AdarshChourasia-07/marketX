package com.marketx.auth.repo;

import com.marketx.auth.domain.KycDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface KycRepository extends JpaRepository<KycDetails, Long> {
    boolean existsByPanAndUserIdNot(String pan, Long userId);
    List<KycDetails> findByStatusAndSubmittedAtBefore(String status, Instant before);
}
