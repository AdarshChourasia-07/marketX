package com.marketx.order.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** The order row is also the saga state: PLACED -> RESERVED -> EXECUTED, or REJECTED / FAILED / CANCELLED. */
@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "client_request_id", nullable = false, length = 64)
    private String clientRequestId;

    @Column(nullable = false, length = 10)
    private String symbol;

    @Column(nullable = false, length = 4)
    private String side;

    @Column(name = "order_type", nullable = false, length = 10)
    private String orderType = "MARKET";

    @Column(nullable = false)
    private int quantity;

    @Column(name = "quote_price", precision = 12, scale = 2)
    private BigDecimal quotePrice;

    @Column(name = "reserved_amount", precision = 15, scale = 2)
    private BigDecimal reservedAmount;

    @Column(name = "fill_price", precision = 12, scale = 2)
    private BigDecimal fillPrice;

    @Column(name = "gross_amount", precision = 15, scale = 2)
    private BigDecimal grossAmount;

    @Column(precision = 15, scale = 2)
    private BigDecimal brokerage;

    @Column(precision = 15, scale = 2)
    private BigDecimal stt;

    @Column(name = "exchange_fee", precision = 15, scale = 2)
    private BigDecimal exchangeFee;

    @Column(precision = 15, scale = 2)
    private BigDecimal gst;

    @Column(name = "stamp_duty", precision = 15, scale = 2)
    private BigDecimal stampDuty;

    @Column(name = "total_charges", precision = 15, scale = 2)
    private BigDecimal totalCharges;

    @Column(name = "net_amount", precision = 15, scale = 2)
    private BigDecimal netAmount;

    @Column(nullable = false, length = 10)
    private String status;

    @Column(name = "reason_code", length = 40)
    private String reasonCode;

    @Column(name = "trade_date", nullable = false)
    private LocalDate tradeDate;

    @Column(name = "placed_at", nullable = false)
    private Instant placedAt;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private int version;

    public String reference() { return "ORDER:" + id; }
}
