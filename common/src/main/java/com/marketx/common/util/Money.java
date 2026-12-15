package com.marketx.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
    public static final BigDecimal TICK = new BigDecimal("0.05");

    private Money() {}

    /** Round money to 2 decimals using banker's rounding (BR-06). */
    public static BigDecimal round(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_EVEN);
    }

    /** Round a price to the nearest multiple of Rs 0.05. */
    public static BigDecimal toTick(BigDecimal price) {
        BigDecimal ticks = price.divide(TICK, 0, RoundingMode.HALF_UP);
        BigDecimal result = ticks.multiply(TICK).setScale(2, RoundingMode.HALF_UP);
        return result.compareTo(TICK) < 0 ? TICK : result;
    }

    public static BigDecimal of(String value) { return new BigDecimal(value); }
}
