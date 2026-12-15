package com.marketx.portfolio.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.marketx.common.events.EventSupport;
import com.marketx.common.events.IncomingEvent;
import com.marketx.common.events.Topics;
import com.marketx.portfolio.service.PortfolioService;
import com.marketx.portfolio.service.WatchlistService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Component
public class PortfolioEventListener {

    private static final Logger log = LoggerFactory.getLogger(PortfolioEventListener.class);

    /** Starter holdings (quantity, buy price) for demo1 and demo2 so the portfolio page has data on day one. */
    private record Starter(int quantity, String price) {}

    private static final Map<Integer, Map<String, Starter>> DEMO_HOLDINGS = Map.of(
            1, Map.of("MXTECH", new Starter(25, "1363.00"), "BHARATBK", new Starter(120, "575.30"),
                    "AYURGEN", new Starter(10, "2199.60"), "SURYAPWR", new Starter(300, "223.70")),
            2, Map.of("VELOCITY", new Starter(40, "888.30"), "JODOTEL", new Starter(30, "1137.40"),
                    "AMRITFD", new Starter(8, "2932.80"), "LOHASTL", new Starter(500, "145.30")));

    private final EventSupport events;
    private final PortfolioService portfolio;
    private final WatchlistService watchlists;
    public PortfolioEventListener(EventSupport events, PortfolioService portfolio, WatchlistService watchlists) {
        this.events = events;
        this.portfolio = portfolio;
        this.watchlists = watchlists;
    }

    @KafkaListener(topics = Topics.USER_REGISTERED)
    @Transactional
    public void onUserRegistered(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        long userId = e.data().path("userId").asLong();
        watchlists.ensureDefault(userId);
        int demoIndex = e.data().path("demoIndex").asInt(0);
        Map<String, Starter> starter = DEMO_HOLDINGS.get(demoIndex);
        if (starter != null) {
            starter.forEach((symbol, s) -> portfolio.transferIn(userId, symbol, s.quantity(), new BigDecimal(s.price())));
            log.info("Starter holdings added for demo user {}", userId);
        }
    }

    @KafkaListener(topics = Topics.ORDER_EXECUTED)
    @Transactional
    public void onOrderExecuted(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        portfolio.applyExecution(d.path("orderId").asLong(), d.path("userId").asLong(), d.path("symbol").asText(),
                d.path("side").asText(), d.path("quantity").asInt(), new BigDecimal(d.path("fillPrice").asText()),
                new BigDecimal(d.path("charges").asText()), Instant.parse(d.path("executedAt").asText()));
    }

    @KafkaListener(topics = Topics.IPO_LISTED)
    @Transactional
    public void onIpoListed(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        long ipoId = d.path("ipoId").asLong();
        String symbol = d.path("symbol").asText();
        BigDecimal issuePrice = new BigDecimal(d.path("issuePrice").asText());
        for (JsonNode a : d.path("allotments")) {
            portfolio.applyIpoAllotment(ipoId, a.path("userId").asLong(), symbol, a.path("shares").asInt(), issuePrice);
        }
    }

}
