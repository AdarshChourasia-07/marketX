package com.marketx.order.service;

import com.marketx.order.web.Dtos.Charges;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ChargeCalculatorTest {

    @Test
    @DisplayName("BUY of Rs 10,000: every charge line is correct")
    void buyTenThousand() {
        Charges c = ChargeCalculator.calculate("BUY", new BigDecimal("10000"));

        assertThat(c.brokerage()).isEqualByComparingTo("10.00"); // 0.1% = 10, under the Rs 20 cap
        assertThat(c.stt()).isEqualByComparingTo("10.00");       // 0.1%
        assertThat(c.exchange()).isEqualByComparingTo("0.30");   // 0.003%
        assertThat(c.gst()).isEqualByComparingTo("1.85");        // 18% of (10.00 + 0.30) = 1.854
        assertThat(c.stamp()).isEqualByComparingTo("1.50");      // 0.015%, buy only
        assertThat(c.total()).isEqualByComparingTo("23.65");
    }

    @Test
    @DisplayName("Brokerage is capped at Rs 20 on a large order")
    void brokerageIsCapped() {
        Charges c = ChargeCalculator.calculate("SELL", new BigDecimal("50000"));

        assertThat(c.brokerage()).isEqualByComparingTo("20.00"); // 0.1% would be 50
    }

    @Test
    @DisplayName("SELL pays no stamp duty")
    void sellHasNoStampDuty() {
        Charges c = ChargeCalculator.calculate("SELL", new BigDecimal("50000"));

        assertThat(c.stamp()).isEqualByComparingTo("0.00");
        assertThat(c.stt()).isEqualByComparingTo("50.00");
        assertThat(c.exchange()).isEqualByComparingTo("1.50");
        assertThat(c.gst()).isEqualByComparingTo("3.87");        // 18% of (20.00 + 1.50)
        assertThat(c.total()).isEqualByComparingTo("75.37");
    }

    @Test
    @DisplayName("Small order: each line is rounded to paise before adding up")
    void smallOrderRoundsEachLine() {
        Charges c = ChargeCalculator.calculate("BUY", new BigDecimal("1234.50"));

        assertThat(c.brokerage()).isEqualByComparingTo("1.23");
        assertThat(c.stt()).isEqualByComparingTo("1.23");
        assertThat(c.exchange()).isEqualByComparingTo("0.04");
        assertThat(c.gst()).isEqualByComparingTo("0.23");
        assertThat(c.stamp()).isEqualByComparingTo("0.19");
        assertThat(c.total()).isEqualByComparingTo("2.92");
    }

    @Test
    @DisplayName("Total is always the sum of the individual charges")
    void totalIsSumOfLines() {
        for (String value : new String[] {"1", "999.95", "15000", "123456.78"}) {
            for (String side : new String[] {"BUY", "SELL"}) {
                Charges c = ChargeCalculator.calculate(side, new BigDecimal(value));
                BigDecimal sum = c.brokerage().add(c.stt()).add(c.exchange()).add(c.gst()).add(c.stamp());
                assertThat(c.total()).isEqualByComparingTo(sum);
            }
        }
    }
}
