package com.marketx.market.engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;

class StockStateTest {

    /** A stock that closed at prevClose yesterday and opens at the same price today. */
    private static StockState stock(String volatility, String circuitPct, String prevClose) {
        StockState s = new StockState(1, "TEST");
        s.describe("Test Ltd", "IT", "#1E2A78", "LISTED", null, volatility,
                new BigDecimal(circuitPct), 1_000_000, BigDecimal.TEN);
        BigDecimal close = new BigDecimal(prevClose);
        s.startSession(close, close, 0.0);
        return s;
    }

    @Test
    @DisplayName("Circuit band is prevClose plus or minus the circuit percent")
    void circuitBand() {
        StockState s = stock("HIGH", "5.00", "100.00");

        assertThat(s.circuitLow()).isEqualByComparingTo("95.00");
        assertThat(s.circuitHigh()).isEqualByComparingTo("105.00");
    }

    @Test
    @DisplayName("A huge upward shock stops at the upper circuit")
    void clampsAtUpperCircuit() {
        StockState s = stock("HIGH", "5.00", "100.00");

        s.step(1_000_000, 0.5);

        assertThat(s.snapshot().ltp()).isEqualByComparingTo("105.00");
        assertThat(s.atCircuit()).isEqualTo("UPPER");
    }

    @Test
    @DisplayName("A huge downward shock stops at the lower circuit")
    void clampsAtLowerCircuit() {
        StockState s = stock("HIGH", "5.00", "100.00");

        s.step(-1_000_000, 0.5);

        assertThat(s.snapshot().ltp()).isEqualByComparingTo("95.00");
        assertThat(s.atCircuit()).isEqualTo("LOWER");
    }

    @Test
    @DisplayName("Over 10,000 random ticks the price stays in the band, on a 0.05 tick, between low and high")
    void randomWalkStaysValid() {
        StockState s = stock("HIGH", "10.00", "250.00");
        Random random = new Random(7);
        BigDecimal tick = new BigDecimal("0.05");

        for (int i = 0; i < 10_000; i++) {
            s.step(random.nextGaussian() * 50, random.nextDouble()); // exaggerated moves so both bands are hit
            StockState.Snapshot snap = s.snapshot();

            assertThat(snap.ltp()).isBetween(snap.circuitLow(), snap.circuitHigh());
            assertThat(snap.ltp().remainder(tick)).isEqualByComparingTo("0");
            assertThat(snap.ltp()).isBetween(snap.low(), snap.high());
        }
    }

    @Test
    @DisplayName("Each tick adds its quantity to volume and price x quantity to turnover")
    void tickAddsVolumeAndTurnover() {
        StockState s = stock("MEDIUM", "20.00", "500.00");

        long qty = s.step(0, 0.5); // MEDIUM trades up to 400 shares a tick, so 0.5 gives 200

        assertThat(qty).isEqualTo(200);
        assertThat(s.snapshot().volume()).isEqualTo(200);
        assertThat(s.snapshot().turnover()).isEqualByComparingTo("100000.00");
    }

    @Test
    @DisplayName("No change in a tick means no circuit flag")
    void notAtCircuitWhenFlat() {
        StockState s = stock("LOW", "20.00", "500.00");

        s.step(0, 0.1);

        assertThat(s.atCircuit()).isNull();
    }
}
