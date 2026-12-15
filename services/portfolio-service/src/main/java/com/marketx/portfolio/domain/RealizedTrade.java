package com.marketx.portfolio.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "realized_trades")
@Getter
@Setter
@NoArgsConstructor
public class RealizedTrade {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 10)
    private String symbol;

    @Column(name = "order_id", nullable = false, unique = true)
    private Long orderId;

    @Column(nullable = false)
    private int quantity;

    @Column(name = "avg_buy_price", nullable = false, precision = 14, scale = 4)
    private BigDecimal avgBuyPrice;

    @Column(name = "sell_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal sellPrice;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal charges;

    @Column(name = "realized_pnl", nullable = false, precision = 15, scale = 2)
    private BigDecimal realizedPnl;

    @Column(name = "financial_year", nullable = false, length = 7)
    private String financialYear;

    @Column(name = "sold_at", nullable = false)
    private Instant soldAt;
}
