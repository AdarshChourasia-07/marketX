package com.marketx.portfolio.web;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    public record HoldingDto(String symbol, String name, String sector, int quantity, int lockedQuantity,
                             BigDecimal avgPrice, BigDecimal ltp, BigDecimal prevClose, BigDecimal invested,
                             BigDecimal currentValue, BigDecimal unrealizedPnl, BigDecimal unrealizedPnlPct,
                             BigDecimal dayPnl) {}

    public record HoldingsResponse(Instant asOf, List<HoldingDto> holdings) {}

    public record Summary(BigDecimal invested, BigDecimal currentValue, BigDecimal unrealizedPnl,
                          BigDecimal unrealizedPnlPct, BigDecimal dayPnl, BigDecimal realizedPnlFy,
                          String financialYear, int holdingsCount) {}

    public record TransactionDto(String type, int quantity, BigDecimal price, String sourceRef, Instant at) {}

    public record HoldingDetail(HoldingDto holding, List<TransactionDto> transactions) {}

    public record RealizedDto(Long orderId, String symbol, int quantity, BigDecimal avgBuyPrice, BigDecimal sellPrice,
                              BigDecimal charges, BigDecimal realizedPnl, Instant soldAt) {}

    public record AllocationDto(String sector, BigDecimal value, BigDecimal pct) {}

    public record WatchItem(String symbol, String name, BigDecimal ltp, BigDecimal change, BigDecimal changePct) {}

    public record WatchlistDto(Long id, String name, List<WatchItem> items) {}

    public record CreateWatchlist(@NotBlank @Size(max = 40) String name) {}

    public record UpdateWatchlist(@Size(max = 40) String name, List<String> symbols) {}

    public record AddSymbol(@NotBlank String symbol) {}

    public record LockRequest(@NotNull Long userId, @NotBlank String symbol, @Min(1) int quantity, @NotBlank String reference) {}

    public record HoldingView(String symbol, int quantity, int lockedQuantity, int freeQuantity, BigDecimal avgPrice) {}
}
