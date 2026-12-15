package com.marketx.portfolio.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "share_locks")
@Getter
@Setter
@NoArgsConstructor
public class ShareLock {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "holding_id", nullable = false)
    private Long holdingId;

    @Column(nullable = false, unique = true, length = 60)
    private String reference;

    @Column(nullable = false)
    private int quantity;

    /** ACTIVE, CONSUMED (sold), RELEASED */
    @Column(nullable = false, length = 10)
    private String status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
