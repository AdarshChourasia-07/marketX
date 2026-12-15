package com.marketx.portfolio.client;

import com.marketx.common.client.InternalClientFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Live prices for holdings and watchlists. If Market is down, values fall back to the average price. */
@Component
public class MarketClient {

    private static final Logger log = LoggerFactory.getLogger(MarketClient.class);

    public record Quote(String symbol, String name, String sector, String status, BigDecimal ltp, BigDecimal prevClose) {}

    private final RestClient client;

    public MarketClient(InternalClientFactory factory, @Value("${marketx.services.market}") String url) {
        this.client = factory.create(url);
    }

    public Map<String, Quote> quotes(Collection<String> symbols) {
        if (symbols.isEmpty()) return Map.of();
        try {
            List<Quote> list = client.get().uri(b -> b.path("/internal/quotes").queryParam("symbols", String.join(",", symbols)).build())
                    .retrieve().body(new ParameterizedTypeReference<List<Quote>>() {});
            return list == null ? Map.of() : list.stream().collect(Collectors.toMap(Quote::symbol, Function.identity(), (a, b) -> a));
        } catch (Exception e) {
            log.warn("Market quotes unavailable: {}", e.getMessage());
            return Map.of();
        }
    }
}
