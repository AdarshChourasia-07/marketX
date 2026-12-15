package com.marketx.integration.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "contract_notes")
@Getter
@Setter
@NoArgsConstructor
public class ContractNote {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "trade_date", nullable = false)
    private LocalDate tradeDate;

    @Column(name = "file_path", nullable = false, length = 300)
    private String filePath;

    @Column(name = "trade_count", nullable = false)
    private int tradeCount;

    @Column(name = "buy_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal buyValue;

    @Column(name = "sell_value", nullable = false, precision = 15, scale = 2)
    private BigDecimal sellValue;

    @Column(name = "total_charges", nullable = false, precision = 15, scale = 2)
    private BigDecimal totalCharges;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
