package com.marketx.portfolio.repo;

import com.marketx.portfolio.domain.WatchlistItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface WatchlistItemRepository extends JpaRepository<WatchlistItem, WatchlistItem.Key> {
    List<WatchlistItem> findByWatchlistIdOrderBySortOrderAsc(Long watchlistId);
    long countByWatchlistId(Long watchlistId);

    @Modifying
    @Query("delete from WatchlistItem i where i.watchlistId = :watchlistId")
    void deleteAllFor(Long watchlistId);
}
