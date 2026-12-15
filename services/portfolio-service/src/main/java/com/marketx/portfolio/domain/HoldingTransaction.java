package com.marketx.portfolio.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Replayable history: holdings can always be rebuilt from these rows. */
@Entity
@Table(name = "holding_transactions")
@Getter
@Setter
@NoArgsConstructor
public class HoldingTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 10)
    private String symbol;

    /** BUY, SELL, IPO_ALLOT, TRANSFER_IN */
    @Column(name = "txn_type", nullable = false, length = 12)
    private String txnType;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @Column(name = "source_ref", nullable = false, length = 60)
    private String sourceRef;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
