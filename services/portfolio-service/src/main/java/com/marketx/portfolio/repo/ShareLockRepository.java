package com.marketx.portfolio.repo;

import com.marketx.portfolio.domain.ShareLock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ShareLockRepository extends JpaRepository<ShareLock, Long> {
    Optional<ShareLock> findByReference(String reference);
}
