package com.marketx.portfolio.repo;

import com.marketx.portfolio.domain.Holding;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface HoldingRepository extends JpaRepository<Holding, Long> {
    Optional<Holding> findByUserIdAndSymbol(Long userId, String symbol);
    List<Holding> findByUserIdAndQuantityGreaterThanOrderBySymbol(Long userId, int min);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Holding h where h.userId = :userId and h.symbol = :symbol")
    Optional<Holding> lock(Long userId, String symbol);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Holding h where h.id = :id")
    Optional<Holding> lockById(Long id);
}
