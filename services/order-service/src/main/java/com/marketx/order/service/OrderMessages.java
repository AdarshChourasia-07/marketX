package com.marketx.order.service;

import java.util.Map;

/** Human-readable text for order reason codes (API Contracts, section 5). */
public final class OrderMessages {

    private static final Map<String, String> TEXT = Map.ofEntries(
            Map.entry("MARKET_CLOSED", "Market is closed"),
            Map.entry("STOCK_NOT_TRADABLE", "This stock is not available for trading"),
            Map.entry("STOCK_HALTED", "Trading in this stock is halted"),
            Map.entry("QTY_OUT_OF_RANGE", "Quantity must be between 1 and 10,000"),
            Map.entry("INSUFFICIENT_BALANCE", "Not enough available balance in your wallet"),
            Map.entry("INSUFFICIENT_HOLDINGS", "You do not hold enough shares to sell"),
            Map.entry("CIRCUIT_HIT", "The stock has hit its circuit limit"),
            Map.entry("PRICE_MOVED_BEYOND_BUFFER", "Price moved too much while placing the order"),
            Map.entry("DOWNSTREAM_ERROR", "A system error occurred; no money or shares were moved"),
            Map.entry("TIMEOUT", "The order took too long and was cancelled"),
            Map.entry("CANCELLED_BY_USER", "Cancelled by you"));

    private OrderMessages() {}

    public static String text(String code) {
        return code == null ? null : TEXT.getOrDefault(code, code);
    }
}
