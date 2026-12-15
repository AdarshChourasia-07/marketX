package com.marketx.ipo.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** DRAFT -> UPCOMING -> OPEN -> CLOSED -> ALLOTTED -> LISTED (or CANCELLED). */
@Entity
@Table(name = "ipos")
@Getter
@Setter
@NoArgsConstructor
public class Ipo {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 10)
    private String symbol;

    @Column(name = "company_name", nullable = false, length = 120)
    private String companyName;

    @Column(length = 20)
    private String sector;

    @Column(length = 1000)
    private String description;

    @Column(name = "price_band_low", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceBandLow;

    @Column(name = "price_band_high", nullable = false, precision = 12, scale = 2)
    private BigDecimal priceBandHigh;

    @Column(name = "lot_size", nullable = false)
    private int lotSize;

    @Column(name = "shares_offered", nullable = false)
    private long sharesOffered;

    @Column(name = "max_lots_retail", nullable = false)
    private int maxLotsRetail = 13;

    @Column(name = "open_date", nullable = false)
    private LocalDate openDate;

    @Column(name = "close_date", nullable = false)
    private LocalDate closeDate;

    @Column(name = "allotment_date", nullable = false)
    private LocalDate allotmentDate;

    @Column(name = "listing_date", nullable = false)
    private LocalDate listingDate;

    @Column(name = "issue_price", precision = 12, scale = 2)
    private BigDecimal issuePrice;

    @Column(name = "listing_price", precision = 12, scale = 2)
    private BigDecimal listingPrice;

    @Column(name = "lots_bid_total", nullable = false)
    private long lotsBidTotal;

    @Column(nullable = false)
    private int applicants;

    @Column(nullable = false, length = 10)
    private String status = "DRAFT";

    @Column(name = "created_by", nullable = false)
    private Long createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private int version;

    public long lotsOffered() { return sharesOffered / lotSize; }
}
