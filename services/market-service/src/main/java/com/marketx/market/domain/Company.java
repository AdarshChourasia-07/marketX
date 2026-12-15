package com.marketx.market.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "companies")
@Getter
@Setter
@NoArgsConstructor
public class Company {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 10)
    private String symbol;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 20)
    private String sector;

    @Column(name = "face_value", nullable = false, precision = 8, scale = 2)
    private BigDecimal faceValue;

    @Column(name = "total_shares", nullable = false)
    private Long totalShares;

    @Column(length = 1000)
    private String description;

    @Column(name = "logo_color", length = 7)
    private String logoColor;

    /** UNLISTED, LISTED, HALTED */
    @Column(nullable = false, length = 10)
    private String status;

    /** Initial or listing price; also the anchor for generated price history. */
    @Column(name = "base_price", precision = 12, scale = 2)
    private BigDecimal basePrice;

    /** LOW, MEDIUM, HIGH */
    @Column(nullable = false, length = 6)
    private String volatility = "MEDIUM";

    @Column(name = "circuit_pct", nullable = false, precision = 4, scale = 2)
    private BigDecimal circuitPct = new BigDecimal("20.00");

    @Column(name = "halt_reason", length = 200)
    private String haltReason;

    @Column(name = "listed_on")
    private LocalDate listedOn;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
