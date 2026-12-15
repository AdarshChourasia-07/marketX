package com.marketx.auth.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "kyc_details")
@Getter
@Setter
@NoArgsConstructor
public class KycDetails {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(length = 10, unique = true)
    private String pan;

    /** PENDING, SUBMITTED, VERIFIED */
    @Column(nullable = false, length = 10)
    private String status = "PENDING";

    @Column(name = "submitted_at")
    private Instant submittedAt;

    @Column(name = "verified_at")
    private Instant verifiedAt;
}
