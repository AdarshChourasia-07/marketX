package com.marketx.order.web;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    public record OrderRequest(@NotBlank String symbol,
                               @NotBlank @Pattern(regexp = "BUY|SELL") String side,
                               @Min(1) @Max(10000) int quantity,
                               String orderType) {}

    public record Charges(BigDecimal brokerage, BigDecimal stt, BigDecimal exchange, BigDecimal gst,
                          BigDecimal stamp, BigDecimal total) {}

    public record Preview(String symbol, String name, String side, int quantity, BigDecimal ltp,
                          BigDecimal estimatedValue, Charges charges, BigDecimal estimatedTotal,
                          BigDecimal amountToBlock, BigDecimal availableBalance, Integer availableQuantity,
                          String marketStatus, boolean canPlace, String reasonCode, String message) {}

    public record OrderDto(Long id, String symbol, String side, String orderType, int quantity, String status,
                           String reasonCode, String reasonMessage, BigDecimal quotePrice, BigDecimal fillPrice,
                           BigDecimal grossAmount, Charges charges, BigDecimal netAmount, LocalDate tradeDate,
                           Instant placedAt, Instant executedAt, Long userId) {}

    public record OrderEventDto(String fromStatus, String toStatus, String detail, Instant at) {}

    public record OrderDetail(OrderDto order, List<OrderEventDto> events) {}

    public record TopTraded(String symbol, BigDecimal value, long quantity) {}

    public record OrderStats(LocalDate tradeDate, java.util.Map<String, Long> byStatus, long total,
                             BigDecimal tradedValue, long activeTraders, List<TopTraded> topTraded) {}
}
