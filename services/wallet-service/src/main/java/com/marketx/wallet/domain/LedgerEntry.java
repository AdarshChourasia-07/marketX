package com.marketx.wallet.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Append-only: the application never updates or deletes ledger rows. */
@Entity
@Table(name = "ledger_entries")
@Getter
@Setter
@NoArgsConstructor
public class LedgerEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "wallet_id", nullable = false)
    private Long walletId;

    /** ADD, WITHDRAW, BLOCK, RELEASE, DEBIT, CREDIT */
    @Column(name = "entry_type", nullable = false, length = 10)
    private String entryType;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(name = "total_after", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalAfter;

    @Column(name = "blocked_after", nullable = false, precision = 15, scale = 2)
    private BigDecimal blockedAfter;

    @Column(nullable = false, length = 60)
    private String reference;

    @Column(length = 200)
    private String description;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
