package com.marketx.portfolio.repo;

import com.marketx.portfolio.domain.Watchlist;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface WatchlistRepository extends JpaRepository<Watchlist, Long> {
    List<Watchlist> findByUserIdOrderBySortOrderAscIdAsc(Long userId);
    long countByUserId(Long userId);
    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);
}
