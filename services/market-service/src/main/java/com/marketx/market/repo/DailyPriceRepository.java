package com.marketx.market.repo;

import com.marketx.market.domain.DailyPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyPriceRepository extends JpaRepository<DailyPrice, DailyPrice.Key> {
    Optional<DailyPrice> findFirstByCompanyIdOrderByTradeDateDesc(Long companyId);
    Optional<DailyPrice> findFirstByCompanyIdAndTradeDateLessThanOrderByTradeDateDesc(Long companyId, LocalDate before);
    List<DailyPrice> findByCompanyIdAndTradeDateGreaterThanEqualOrderByTradeDateAsc(Long companyId, LocalDate from);
    List<DailyPrice> findByTradeDate(LocalDate date);
    long countByCompanyId(Long companyId);

    @Query("select max(d.high) from DailyPrice d where d.companyId = :companyId and d.tradeDate >= :from")
    BigDecimal maxHigh(Long companyId, LocalDate from);

    @Query("select min(d.low) from DailyPrice d where d.companyId = :companyId and d.tradeDate >= :from")
    BigDecimal minLow(Long companyId, LocalDate from);
}
