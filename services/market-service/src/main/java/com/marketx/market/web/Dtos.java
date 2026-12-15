package com.marketx.market.web;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public final class Dtos {
    private Dtos() {}

    public record StockQuote(String symbol, String name, String sector, String logoColor, String status,
                             BigDecimal ltp, BigDecimal change, BigDecimal changePct, BigDecimal open,
                             BigDecimal high, BigDecimal low, BigDecimal prevClose, long volume) {}

    public record StockDetail(String symbol, String name, String sector, String logoColor, String status,
                              String haltReason, String description, BigDecimal faceValue, long totalShares,
                              BigDecimal marketCap, BigDecimal ltp, BigDecimal change, BigDecimal changePct,
                              BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal prevClose, long volume,
                              BigDecimal turnover, BigDecimal circuitLow, BigDecimal circuitHigh,
                              BigDecimal week52High, BigDecimal week52Low, String volatility, BigDecimal circuitPct,
                              LocalDate listedOn, String marketStatus, Instant asOf) {}

    public record CandleDto(long t, BigDecimal o, BigDecimal h, BigDecimal l, BigDecimal c, long v) {}

    public record CandleSeries(String symbol, String range, String interval, java.util.List<CandleDto> candles) {}

    public record Movers(java.util.List<StockQuote> gainers, java.util.List<StockQuote> losers,
                         java.util.List<StockQuote> active) {}

    public record CompanyDto(Long id, String symbol, String name, String sector, BigDecimal faceValue, long totalShares,
                             String description, String logoColor, String status, BigDecimal basePrice,
                             String volatility, BigDecimal circuitPct, String haltReason, LocalDate listedOn,
                             BigDecimal ltp) {}

    public record InternalQuote(String symbol, String name, String sector, String status, BigDecimal ltp,
                                BigDecimal prevClose, String marketStatus, BigDecimal circuitLow,
                                BigDecimal circuitHigh, String atCircuit, Instant ts) {}

    public record EodRow(String symbol, String name, String series, BigDecimal open, BigDecimal high, BigDecimal low,
                         BigDecimal close, BigDecimal prevClose, long volume, BigDecimal turnover) {}

    public record CreateCompanyRequest(
            @NotBlank @Pattern(regexp = "^[A-Z]{3,10}$", message = "3-10 upper-case letters") String symbol,
            @NotBlank @Size(max = 120) String name,
            @NotBlank String sector,
            @NotNull @DecimalMin("1.00") BigDecimal faceValue,
            @NotNull @Min(1000) Long totalShares,
            @Size(max = 1000) String description,
            @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "Colour like #1E88E5") String logoColor) {}

    public record UpdateCompanyRequest(@Size(max = 120) String name, String sector,
                                       @Size(max = 1000) String description,
                                       @Pattern(regexp = "^#[0-9A-Fa-f]{6}$") String logoColor) {}

    public record ListRequest(@NotNull @DecimalMin("1.00") BigDecimal price) {}

    public record SettingsRequest(@NotBlank @Pattern(regexp = "LOW|MEDIUM|HIGH") String volatility,
                                  @NotNull BigDecimal circuitPct) {}

    public record HaltRequest(@NotBlank @Size(max = 200) String reason) {}

    public record HolidayRequest(@NotNull LocalDate date, @NotBlank @Size(max = 100) String name) {}
}
