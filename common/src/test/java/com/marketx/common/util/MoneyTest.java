package com.marketx.common.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @Test
    @DisplayName("toTick rounds a price to the nearest 0.05")
    void toTickRoundsToNearestFivePaise() {
        assertThat(Money.toTick(new BigDecimal("101.02"))).isEqualByComparingTo("101.00");
        assertThat(Money.toTick(new BigDecimal("101.03"))).isEqualByComparingTo("101.05");
        assertThat(Money.toTick(new BigDecimal("250"))).isEqualByComparingTo("250.00");
    }

    @Test
    @DisplayName("toTick rounds an exact half-tick up")
    void toTickRoundsHalfUp() {
        assertThat(Money.toTick(new BigDecimal("101.025"))).isEqualByComparingTo("101.05");
    }

    @Test
    @DisplayName("toTick never returns less than one tick (0.05)")
    void toTickHasFloorOfOneTick() {
        assertThat(Money.toTick(new BigDecimal("0.01"))).isEqualByComparingTo("0.05");
    }

    @Test
    @DisplayName("toTick always returns two decimal places")
    void toTickHasScaleTwo() {
        assertThat(Money.toTick(new BigDecimal("250")).scale()).isEqualTo(2);
    }

    @Test
    @DisplayName("round uses banker's rounding: a half goes to the even digit")
    void roundUsesHalfEven() {
        assertThat(Money.round(new BigDecimal("2.345"))).isEqualByComparingTo("2.34");
        assertThat(Money.round(new BigDecimal("2.355"))).isEqualByComparingTo("2.36");
        assertThat(Money.round(new BigDecimal("10.005"))).isEqualByComparingTo("10.00");
    }
}
