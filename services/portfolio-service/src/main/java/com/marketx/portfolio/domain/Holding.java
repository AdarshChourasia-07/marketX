package com.marketx.portfolio.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "holdings")
@Getter
@Setter
@NoArgsConstructor
public class Holding {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 10)
    private String symbol;

    @Column(nullable = false)
    private int quantity;

    /** Shares reserved for pending SELL orders. */
    @Column(name = "locked_quantity", nullable = false)
    private int lockedQuantity;

    /** Kept with 4 decimals so repeated averaging does not drift; shown with 2. */
    @Column(name = "avg_price", nullable = false, precision = 14, scale = 4)
    private BigDecimal avgPrice = BigDecimal.ZERO;

    @Column(name = "invested_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal investedAmount = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private int version;

    public int freeQuantity() { return quantity - lockedQuantity; }
}
