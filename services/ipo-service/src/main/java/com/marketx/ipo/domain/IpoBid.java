package com.marketx.ipo.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "ipo_bids")
@Getter
@Setter
@NoArgsConstructor
public class IpoBid {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "ipo_id", nullable = false)
    private Long ipoId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private int lots;

    @Column(name = "bid_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal bidPrice;

    @Column(name = "cut_off", nullable = false)
    private boolean cutOff;

    @Column(name = "blocked_amount", nullable = false, precision = 15, scale = 2)
    private BigDecimal blockedAmount;

    /** ACTIVE, WITHDRAWN, INELIGIBLE, ALLOTTED, NOT_ALLOTTED, CANCELLED */
    @Column(nullable = false, length = 12)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private int version;

    /** The wallet block reference for this bid. One bid per investor per IPO. */
    public String reference() { return "IPO:" + ipoId + ":" + userId; }
}
