package com.marketx.order.service;

import com.marketx.common.util.Money;
import com.marketx.order.web.Dtos.Charges;

import java.math.BigDecimal;

/** Simulated charges (BR-04). Not real brokerage rates. */
public final class ChargeCalculator {

    private static final BigDecimal BROKERAGE_RATE = new BigDecimal("0.001");
    private static final BigDecimal BROKERAGE_CAP = new BigDecimal("20");
    private static final BigDecimal STT_RATE = new BigDecimal("0.001");
    private static final BigDecimal EXCHANGE_RATE = new BigDecimal("0.00003");
    private static final BigDecimal GST_RATE = new BigDecimal("0.18");
    private static final BigDecimal STAMP_RATE = new BigDecimal("0.00015");

    private ChargeCalculator() {}

    public static Charges calculate(String side, BigDecimal tradeValue) {
        BigDecimal brokerage = Money.round(tradeValue.multiply(BROKERAGE_RATE).min(BROKERAGE_CAP));
        BigDecimal stt = Money.round(tradeValue.multiply(STT_RATE));
        BigDecimal exchange = Money.round(tradeValue.multiply(EXCHANGE_RATE));
        BigDecimal gst = Money.round(brokerage.add(exchange).multiply(GST_RATE));
        BigDecimal stamp = "BUY".equals(side) ? Money.round(tradeValue.multiply(STAMP_RATE)) : BigDecimal.ZERO.setScale(2);
        BigDecimal total = brokerage.add(stt).add(exchange).add(gst).add(stamp);
        return new Charges(brokerage, stt, exchange, gst, stamp, total);
    }
}
