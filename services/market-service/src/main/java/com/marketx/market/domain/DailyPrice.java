package com.marketx.market.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

@Entity
@Table(name = "daily_prices")
@IdClass(DailyPrice.Key.class)
@Getter
@Setter
@NoArgsConstructor
public class DailyPrice {
    @Id
    @Column(name = "company_id")
    private Long companyId;

    @Id
    @Column(name = "trade_date")
    private LocalDate tradeDate;

    @Column(name = "open_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal open;

    @Column(name = "high_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal high;

    @Column(name = "low_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal low;

    @Column(name = "close_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal close;

    @Column(name = "prev_close", nullable = false, precision = 12, scale = 2)
    private BigDecimal prevClose;

    @Column(nullable = false)
    private long volume;

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal turnover = BigDecimal.ZERO;

    public static class Key implements Serializable {
        private Long companyId;
        private LocalDate tradeDate;

        public Key() {}

        public Key(Long companyId, LocalDate tradeDate) {
            this.companyId = companyId;
            this.tradeDate = tradeDate;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(companyId, k.companyId) && Objects.equals(tradeDate, k.tradeDate);
        }

        @Override
        public int hashCode() { return Objects.hash(companyId, tradeDate); }
    }
}
