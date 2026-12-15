package com.marketx.notification.events;

import com.fasterxml.jackson.databind.JsonNode;
import com.marketx.common.events.EventSupport;
import com.marketx.common.events.IncomingEvent;
import com.marketx.common.events.Topics;
import com.marketx.notification.service.NotificationService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** Turns business events into user notifications (FR-NTF-001). Never on the critical path of a trade. */
@Component
public class NotificationListener {

    private static final NumberFormat INR = NumberFormat.getCurrencyInstance(Locale.of("en", "IN"));

    private final EventSupport events;
    private final NotificationService notifications;

    public NotificationListener(EventSupport events, NotificationService notifications) {
        this.events = events;
        this.notifications = notifications;
    }

    @KafkaListener(topics = Topics.ORDER_EXECUTED)
    @Transactional
    public void orderExecuted(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        long userId = d.path("userId").asLong();
        boolean buy = "BUY".equals(d.path("side").asText());
        String text = (buy ? "Bought " : "Sold ") + d.path("quantity").asInt() + " " + d.path("symbol").asText()
                + " @ " + money(d.path("fillPrice")) + ". Net " + (buy ? "paid " : "received ") + money(d.path("netAmount")) + ".";
        notifications.notify(userId, "ORDER_EXECUTED", (buy ? "Buy" : "Sell") + " order executed", text,
                "/orders", e.eventId());
        notifications.pushOrderUpdate(userId, orderPush(d, "EXECUTED"));
    }

    @KafkaListener(topics = Topics.ORDER_FAILED)
    @Transactional
    public void orderFailed(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        long userId = d.path("userId").asLong();
        String status = d.path("status").asText();
        String title = "CANCELLED".equals(status) ? "Order cancelled" : "Order " + status.toLowerCase();
        String text = d.path("side").asText() + " " + d.path("quantity").asInt() + " " + d.path("symbol").asText()
                + ": " + d.path("message").asText();
        notifications.notify(userId, "ORDER_FAILED", title, text, "/orders", e.eventId());
        notifications.pushOrderUpdate(userId, orderPush(d, status));
    }

    @KafkaListener(topics = Topics.IPO_ALLOTTED)
    @Transactional
    public void ipoAllotted(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        int shares = d.path("sharesAllotted").asInt();
        String company = d.path("companyName").asText();
        String text = shares > 0
                ? "You were allotted " + shares + " shares of " + company + ". " + money(d.path("amountDebited"))
                  + " debited; " + money(d.path("amountReleased")) + " released. Shares arrive on listing day."
                : "No shares were allotted for " + company + ". " + money(d.path("amountReleased")) + " has been released.";
        notifications.notify(d.path("userId").asLong(), "IPO_ALLOTTED",
                shares > 0 ? "IPO allotted: " + d.path("symbol").asText() : "IPO not allotted", text, "/ipo", e.eventId());
    }

    @KafkaListener(topics = Topics.IPO_LISTED)
    @Transactional
    public void ipoListed(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        for (JsonNode a : d.path("allotments")) {
            String text = a.path("shares").asInt() + " shares of " + d.path("companyName").asText()
                    + " are now in your holdings. Listed at " + money(d.path("listingPrice"))
                    + " (issue price " + money(d.path("issuePrice")) + ").";
            notifications.notify(a.path("userId").asLong(), "IPO_LISTED", d.path("symbol").asText() + " listed today",
                    text, "/portfolio", e.eventId());
        }
    }

    @KafkaListener(topics = Topics.WALLET_UPDATED)
    @Transactional
    public void walletUpdated(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        JsonNode d = e.data();
        String type = d.path("entryType").asText();
        if (!"ADD".equals(type) && !"WITHDRAW".equals(type)) return;
        boolean add = "ADD".equals(type);
        notifications.notify(d.path("userId").asLong(), "WALLET", add ? "Money added" : "Withdrawal processed",
                money(d.path("amount")) + (add ? " added to" : " withdrawn from") + " your wallet. Available balance "
                        + money(d.path("available")) + ".", "/wallet", e.eventId());
    }

    @KafkaListener(topics = Topics.USER_KYC_VERIFIED)
    @Transactional
    public void kycVerified(String message) {
        IncomingEvent e = events.parse(message);
        if (!events.firstTime(e)) return;
        notifications.notify(e.data().path("userId").asLong(), "KYC", "KYC verified",
                "Your PAN is verified. You can now trade, apply for IPOs and withdraw money.", "/profile", e.eventId());
    }

    private static String money(JsonNode node) {
        try {
            return INR.format(new BigDecimal(node.asText()));
        } catch (Exception ex) {
            return node.asText();
        }
    }

    private static Map<String, Object> orderPush(JsonNode d, String status) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("orderId", d.path("orderId").asLong());
        m.put("status", status);
        m.put("symbol", d.path("symbol").asText());
        m.put("fillPrice", d.has("fillPrice") ? d.path("fillPrice").asText() : null);
        return m;
    }
}
