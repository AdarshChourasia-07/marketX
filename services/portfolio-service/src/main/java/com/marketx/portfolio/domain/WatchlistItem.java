package com.marketx.portfolio.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "watchlist_items")
@IdClass(WatchlistItem.Key.class)
@Getter
@Setter
@NoArgsConstructor
public class WatchlistItem {
    @Id
    @Column(name = "watchlist_id")
    private Long watchlistId;

    @Id
    @Column(length = 10)
    private String symbol;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "added_at", nullable = false)
    private Instant addedAt;

    public static class Key implements Serializable {
        private Long watchlistId;
        private String symbol;

        public Key() {}

        public Key(Long watchlistId, String symbol) {
            this.watchlistId = watchlistId;
            this.symbol = symbol;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(watchlistId, k.watchlistId) && Objects.equals(symbol, k.symbol);
        }

        @Override
        public int hashCode() { return Objects.hash(watchlistId, symbol); }
    }
}
