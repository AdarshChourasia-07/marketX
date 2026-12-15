package com.marketx.order.client;

import com.marketx.common.client.InternalClientFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/** Typed calls to Market, Wallet and Portfolio /internal APIs. Errors arrive as ApiException. */
@Component
public class Clients {

    public record Quote(String symbol, String name, String sector, String status, BigDecimal ltp, BigDecimal prevClose,
                        String marketStatus, BigDecimal circuitLow, BigDecimal circuitHigh, String atCircuit, Instant ts) {}

    public record WalletView(Long userId, BigDecimal total, BigDecimal blocked, BigDecimal available) {}

    public record BlockResult(String reference, BigDecimal amount, BigDecimal remaining, BigDecimal debited,
                              String status, BigDecimal availableAfter) {}

    public record HoldingView(String symbol, int quantity, int lockedQuantity, int freeQuantity, BigDecimal avgPrice) {}

    private final RestClient market;
    private final RestClient wallet;
    private final RestClient portfolio;

    public Clients(InternalClientFactory factory,
                   @Value("${marketx.services.market}") String marketUrl,
                   @Value("${marketx.services.wallet}") String walletUrl,
                   @Value("${marketx.services.portfolio}") String portfolioUrl) {
        this.market = factory.create(marketUrl);
        this.wallet = factory.create(walletUrl);
        this.portfolio = factory.create(portfolioUrl);
    }

    public Quote quote(String symbol) {
        return market.get().uri("/internal/quotes/{s}", symbol).retrieve().body(Quote.class);
    }

    public WalletView wallet(Long userId) {
        return wallet.get().uri("/internal/wallets/{id}", userId).retrieve().body(WalletView.class);
    }

    public BlockResult block(Long userId, String reference, BigDecimal amount, String description) {
        return wallet.post().uri("/internal/blocks")
                .body(Map.of("userId", userId, "reference", reference, "amount", amount, "description", description))
                .retrieve().body(BlockResult.class);
    }

    public BlockResult debit(String reference, BigDecimal amount, String description) {
        return wallet.post().uri("/internal/blocks/{r}/debit", reference)
                .body(Map.of("amount", amount, "releaseRemainder", true, "description", description))
                .retrieve().body(BlockResult.class);
    }

    public BlockResult release(String reference) {
        return wallet.post().uri("/internal/blocks/{r}/release", reference)
                .body(Map.of("description", "Order cancelled or failed, funds released"))
                .retrieve().body(BlockResult.class);
    }

    public void credit(Long userId, String reference, BigDecimal amount, String description) {
        wallet.post().uri("/internal/credits")
                .body(Map.of("userId", userId, "reference", reference, "amount", amount, "description", description))
                .retrieve().toBodilessEntity();
    }

    public HoldingView holding(Long userId, String symbol) {
        return portfolio.get().uri("/internal/holdings/{u}/{s}", userId, symbol).retrieve().body(HoldingView.class);
    }

    public void lockShares(Long userId, String symbol, int quantity, String reference) {
        portfolio.post().uri("/internal/locks")
                .body(Map.of("userId", userId, "symbol", symbol, "quantity", quantity, "reference", reference))
                .retrieve().toBodilessEntity();
    }

    public void releaseShares(String reference) {
        portfolio.post().uri("/internal/locks/{r}/release", reference).retrieve().toBodilessEntity();
    }
}
