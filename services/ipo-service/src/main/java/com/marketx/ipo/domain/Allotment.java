package com.marketx.ipo.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "allotments")
@Getter
@Setter
@NoArgsConstructor
public class Allotment {
    @Id
    @Column(name = "bid_id")
    private Long bidId;

    @Column(name = "ipo_id", nullable = false)
    private Long ipoId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "lots_allotted", nullable = false)
    private int lotsAllotted;

    @Column(name = "shares_allotted", nullable = false)
    private int sharesAllotted;

    @Column(name = "amount_debited", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountDebited;

    @Column(name = "amount_released", nullable = false, precision = 15, scale = 2)
    private BigDecimal amountReleased;

    @Column(name = "allotted_at", nullable = false)
    private Instant allottedAt;
}
