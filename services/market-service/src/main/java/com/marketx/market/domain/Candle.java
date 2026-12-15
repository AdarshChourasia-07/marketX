package com.marketx.market.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/** One-minute OHLCV bar. bucket_start is the minute in UTC. */
@Entity
@Table(name = "candles_1m")
@IdClass(Candle.Key.class)
@Getter
@Setter
@NoArgsConstructor
public class Candle {
    @Id
    @Column(name = "company_id")
    private Long companyId;

    @Id
    @Column(name = "bucket_start")
    private Instant bucketStart;

    @Column(name = "open_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal open;

    @Column(name = "high_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal high;

    @Column(name = "low_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal low;

    @Column(name = "close_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal close;

    @Column(nullable = false)
    private long volume;

    public static class Key implements Serializable {
        private Long companyId;
        private Instant bucketStart;

        public Key() {}

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(companyId, k.companyId) && Objects.equals(bucketStart, k.bucketStart);
        }

        @Override
        public int hashCode() { return Objects.hash(companyId, bucketStart); }
    }
}
