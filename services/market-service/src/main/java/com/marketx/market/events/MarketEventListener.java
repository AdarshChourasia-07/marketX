package com.marketx.market.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.marketx.common.events.EventSupport;
import com.marketx.common.events.IncomingEvent;
import com.marketx.common.events.Topics;
import com.marketx.market.engine.PriceEngine;
import com.marketx.market.service.CompanyService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Component
public class MarketEventListener {

    private final EventSupport events;
    private final PriceEngine engine;
    private final CompanyService companies;

    public MarketEventListener(EventSupport events, PriceEngine engine, CompanyService companies) {
        this.events = events;
        this.engine = engine;
        this.companies = companies;
    }

    /** Real fills add to the stock's traded volume. */
    @KafkaListener(topics = Topics.ORDER_EXECUTED)
    @Transactional
    public void onOrderExecuted(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        engine.addVolume(d.path("symbol").asText(), d.path("quantity").asLong(), new BigDecimal(d.path("fillPrice").asText()));
    }

    /** An IPO has listed: start trading the stock. */
    @KafkaListener(topics = Topics.IPO_LISTED)
    @Transactional
    public void onIpoListed(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        companies.listFromIpo(d.path("symbol").asText(), new BigDecimal(d.path("issuePrice").asText()),
                new BigDecimal(d.path("listingPrice").asText()));
    }
}
