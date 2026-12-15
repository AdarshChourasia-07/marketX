package com.marketx.ipo.client;

import com.marketx.common.client.InternalClientFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Map;

@Component
public class Clients {

    public record Company(String symbol, String name, String sector, String status, String description) {}

    private final RestClient market;
    private final RestClient wallet;

    public Clients(InternalClientFactory factory,
                   @Value("${marketx.services.market}") String marketUrl,
                   @Value("${marketx.services.wallet}") String walletUrl) {
        this.market = factory.create(marketUrl);
        this.wallet = factory.create(walletUrl);
    }

    public Company company(String symbol) {
        return market.get().uri("/internal/companies/{s}", symbol).retrieve().body(Company.class);
    }

    public void block(Long userId, String reference, BigDecimal amount, String description) {
        wallet.post().uri("/internal/blocks")
                .body(Map.of("userId", userId, "reference", reference, "amount", amount, "description", description))
                .retrieve().toBodilessEntity();
    }

    public void adjust(String reference, BigDecimal amount) {
        wallet.patch().uri("/internal/blocks/{r}", reference).body(Map.of("amount", amount)).retrieve().toBodilessEntity();
    }

    public void debit(String reference, BigDecimal amount, String description) {
        wallet.post().uri("/internal/blocks/{r}/debit", reference)
                .body(Map.of("amount", amount, "releaseRemainder", true, "description", description))
                .retrieve().toBodilessEntity();
    }

    public void release(String reference, String description) {
        wallet.post().uri("/internal/blocks/{r}/release", reference)
                .body(Map.of("description", description)).retrieve().toBodilessEntity();
    }
}
