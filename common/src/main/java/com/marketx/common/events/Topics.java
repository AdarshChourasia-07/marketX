package com.marketx.common.events;

/** Kafka topic names (see Architecture doc, section 5). Each has a ".dlt" dead-letter twin. */
public final class Topics {
    public static final String USER_REGISTERED = "mx.user.registered";
    public static final String USER_KYC_VERIFIED = "mx.user.kyc-verified";
    public static final String WALLET_UPDATED = "mx.wallet.updated";
    public static final String ORDER_EXECUTED = "mx.order.executed";
    public static final String ORDER_FAILED = "mx.order.failed";
    public static final String IPO_ALLOTTED = "mx.ipo.allotted";
    public static final String IPO_LISTED = "mx.ipo.listed";
    public static final String MARKET_CLOSED = "mx.market.closed";

    private Topics() {}
}
