package com.marketx.ipo.web;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class Dtos {
    private Dtos() {}

    public record Subscription(long lotsOffered, long lotsBid, BigDecimal times, int applicants) {}

    public record IpoDto(Long id, String symbol, String companyName, String sector, String description,
                         BigDecimal priceBandLow, BigDecimal priceBandHigh, int lotSize, BigDecimal minInvestment,
                         int maxLots, long sharesOffered, BigDecimal issueSize, LocalDate openDate, LocalDate closeDate,
                         LocalDate allotmentDate, LocalDate listingDate, BigDecimal issuePrice, BigDecimal listingPrice,
                         BigDecimal listingGainPct, String status, Subscription subscription) {}

    public record AllotmentDto(int lotsAllotted, int sharesAllotted, BigDecimal amountDebited,
                               BigDecimal amountReleased, Instant allottedAt) {}

    public record BidDto(Long bidId, Long ipoId, String symbol, String companyName, String ipoStatus, Long userId,
                         int lots, int shares, BigDecimal bidPrice, boolean cutOff, BigDecimal blockedAmount,
                         String status, AllotmentDto allotment, Instant createdAt) {}

    public record BidRequest(@Min(1) int lots, @DecimalMin("1.00") BigDecimal bidPrice, boolean cutOff) {}

    public record CreateIpoRequest(@NotBlank String symbol,
                                   @NotNull @DecimalMin("1.00") BigDecimal priceBandLow,
                                   @NotNull @DecimalMin("1.00") BigDecimal priceBandHigh,
                                   @Min(1) int lotSize,
                                   @Min(1) long sharesOffered,
                                   @Min(1) @Max(100) Integer maxLotsRetail,
                                   @NotNull LocalDate openDate,
                                   @NotNull LocalDate closeDate,
                                   @NotNull LocalDate allotmentDate,
                                   @NotNull LocalDate listingDate) {}

    public record ListingRequest(@DecimalMin("1.00") BigDecimal listingPrice) {}

    public record AllotmentResult(Long ipoId, String symbol, BigDecimal issuePrice, int lotSize, long lotsOffered,
                                  long lotsBid, int applicants, List<AllotmentRow> rows) {}

    public record AllotmentRow(Long bidId, Long userId, int lotsApplied, int lotsAllotted, int sharesAllotted,
                               BigDecimal amountDebited, BigDecimal amountReleased) {}
}
