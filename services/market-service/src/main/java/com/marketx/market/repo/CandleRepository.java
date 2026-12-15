package com.marketx.market.repo;

import com.marketx.market.domain.Candle;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface CandleRepository extends JpaRepository<Candle, Candle.Key> {
    List<Candle> findByCompanyIdAndBucketStartGreaterThanEqualOrderByBucketStartAsc(Long companyId, Instant from);
    boolean existsByBucketStartGreaterThanEqual(Instant from);

    @Modifying
    @Query("delete from Candle c where c.bucketStart < :before")
    int deleteOlderThan(Instant before);
}
