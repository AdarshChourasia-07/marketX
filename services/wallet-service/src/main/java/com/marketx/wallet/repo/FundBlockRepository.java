package com.marketx.wallet.repo;

import com.marketx.wallet.domain.FundBlock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface FundBlockRepository extends JpaRepository<FundBlock, Long> {
    Optional<FundBlock> findByReference(String reference);
}
