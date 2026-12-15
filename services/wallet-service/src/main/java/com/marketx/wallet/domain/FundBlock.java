package com.marketx.wallet.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Money reserved for a pending order or IPO bid, identified by a business reference like ORDER:9812. */
@Entity
@Table(name = "fund_blocks")
@Getter
@Setter
@NoArgsConstructor
public class FundBlock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    @Column(nullable = false, unique = true, length = 60)
    private String reference;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal remaining;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal debited = BigDecimal.ZERO;

    /** ACTIVE, SETTLED (debited), RELEASED */
    @Column(nullable = false, length = 10)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
