package com.marketx.wallet.web;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

public final class Dtos {
    private Dtos() {}

    public record AmountRequest(@NotNull @DecimalMin("1.00") @Digits(integer = 13, fraction = 2) BigDecimal amount) {}

    public record WalletDto(Long userId, BigDecimal total, BigDecimal blocked, BigDecimal available,
                            String currency, Instant updatedAt) {}

    public record LedgerDto(Long id, String type, BigDecimal amount, BigDecimal totalAfter, BigDecimal blockedAfter,
                            BigDecimal availableAfter, String reference, String description, Instant createdAt) {}

    // ---- internal API
    public record BlockRequest(@NotNull Long userId, @NotBlank String reference,
                               @NotNull @Positive BigDecimal amount, String description) {}

    public record DebitRequest(@NotNull @Positive BigDecimal amount, boolean releaseRemainder, String description) {}

    public record ReleaseRequest(@Positive BigDecimal amount, String description) {}

    public record AdjustRequest(@NotNull @Positive BigDecimal amount) {}

    public record CreditRequest(@NotNull Long userId, @NotBlank String reference,
                                @NotNull @Positive BigDecimal amount, String description) {}

    public record BlockDto(String reference, BigDecimal amount, BigDecimal remaining, BigDecimal debited,
                           String status, BigDecimal availableAfter) {}
}
