package com.marketx.portfolio.repo;

import com.marketx.portfolio.domain.HoldingTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HoldingTransactionRepository extends JpaRepository<HoldingTransaction, Long> {
    boolean existsBySourceRefAndTxnType(String sourceRef, String txnType);
    List<HoldingTransaction> findByUserIdAndSymbolOrderByIdDesc(Long userId, String symbol);
}
