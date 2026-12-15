package com.marketx.portfolio.repo;

import com.marketx.portfolio.domain.RealizedTrade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;

public interface RealizedTradeRepository extends JpaRepository<RealizedTrade, Long> {
    Page<RealizedTrade> findByUserIdAndFinancialYear(Long userId, String financialYear, Pageable pageable);

    @Query("select coalesce(sum(r.realizedPnl), 0) from RealizedTrade r where r.userId = :userId and r.financialYear = :fy")
    BigDecimal totalFor(Long userId, String fy);
}
