package com.marketx.market.engine;

import com.marketx.common.util.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Live, in-memory state of one stock for the current session. The price engine is the only writer;
 * readers take a consistent {@link Snapshot}. "exact" keeps the un-rounded price so that low-priced
 * stocks still drift even when one tick is smaller than Rs 0.05.
 */
public class StockState {

    public record Snapshot(long companyId, String symbol, String name, String sector, String logoColor,
                           String status, String haltReason, String volatility, BigDecimal circuitPct,
                           long totalShares, BigDecimal faceValue,
                           BigDecimal ltp, BigDecimal open, BigDecimal high, BigDecimal low, BigDecimal prevClose,
                           long volume, BigDecimal turnover, BigDecimal change, BigDecimal changePct,
                           BigDecimal circuitLow, BigDecimal circuitHigh) {}

    private final long companyId;
    private final String symbol;
    private String name;
    private String sector;
    private String logoColor;
    private String status;
    private String haltReason;
    private String volatility;
    private BigDecimal circuitPct;
    private long totalShares;
    private BigDecimal faceValue;

    private double exact;
    private BigDecimal ltp;
    private BigDecimal open;
    private BigDecimal high;
    private BigDecimal low;
    private BigDecimal prevClose;
    private long volume;
    private BigDecimal turnover = BigDecimal.ZERO;
    private double dayBias;

    public StockState(long companyId, String symbol) {
        this.companyId = companyId;
        this.symbol = symbol;
    }

    public long companyId() { return companyId; }
    public String symbol() { return symbol; }

    public synchronized void describe(String name, String sector, String logoColor, String status, String haltReason,
                                      String volatility, BigDecimal circuitPct, long totalShares, BigDecimal faceValue) {
        this.name = name;
        this.sector = sector;
        this.logoColor = logoColor;
        this.status = status;
        this.haltReason = haltReason;
        this.volatility = volatility;
        this.circuitPct = circuitPct;
        this.totalShares = totalShares;
        this.faceValue = faceValue;
    }

    public synchronized void setStatus(String status, String haltReason) {
        this.status = status;
        this.haltReason = haltReason;
    }

    public synchronized void setSettings(String volatility, BigDecimal circuitPct) {
        this.volatility = volatility;
        this.circuitPct = circuitPct;
    }

    public synchronized String status() { return status; }

    /** Starts a new session: today's open is set from the previous close plus a small random gap. */
    public synchronized void startSession(BigDecimal prevClose, BigDecimal open, double dayBias) {
        this.prevClose = prevClose;
        this.open = open;
        this.ltp = open;
        this.exact = open.doubleValue();
        this.high = open;
        this.low = open;
        this.volume = 0;
        this.turnover = BigDecimal.ZERO;
        this.dayBias = dayBias;
    }

    /** Restores the session after a restart (values read from Redis). */
    public synchronized void restore(BigDecimal prevClose, BigDecimal open, BigDecimal high, BigDecimal low,
                                     BigDecimal ltp, double exact, long volume, BigDecimal turnover, double dayBias) {
        this.prevClose = prevClose;
        this.open = open;
        this.high = high;
        this.low = low;
        this.ltp = ltp;
        this.exact = exact;
        this.volume = volume;
        this.turnover = turnover;
        this.dayBias = dayBias;
    }

    /** Overrides the day's opening range (used when intraday history is generated on first start). */
    public synchronized void setDayRange(BigDecimal open, BigDecimal high, BigDecimal low, long volume) {
        this.open = open;
        this.high = high.max(this.ltp);
        this.low = low.min(this.ltp);
        this.volume = volume;
    }

    /**
     * One random-walk step (BR-01) with a weak pull toward the day's target, clamped to the circuit band (BR-02).
     * Returns the simulated volume traded in this tick.
     */
    public synchronized long step(double gaussian, double uniform) {
        double sigma = switch (volatility) {
            case "LOW" -> 0.00006;
            case "HIGH" -> 0.00025;
            default -> 0.00012;
        };
        double target = open.doubleValue() * (1 + dayBias);
        double pull = 0.00005 * (target - exact) / target;
        double next = exact * (1 + sigma * gaussian + pull);
        double lowBand = circuitLow().doubleValue();
        double highBand = circuitHigh().doubleValue();
        next = Math.max(lowBand, Math.min(highBand, next));
        exact = next;
        BigDecimal price = Money.toTick(BigDecimal.valueOf(next));
        if (price.compareTo(circuitLow()) < 0) price = circuitLow();
        if (price.compareTo(circuitHigh()) > 0) price = circuitHigh();
        ltp = price;
        if (price.compareTo(high) > 0) high = price;
        if (price.compareTo(low) < 0) low = price;
        double volFactor = switch (volatility) {
            case "LOW" -> 120;
            case "HIGH" -> 900;
            default -> 400;
        };
        long qty = (long) (uniform * volFactor);
        addTrade(qty, price);
        return qty;
    }

    public synchronized void addTrade(long qty, BigDecimal price) {
        volume += qty;
        turnover = turnover.add(price.multiply(BigDecimal.valueOf(qty)));
    }

    public synchronized BigDecimal circuitLow() {
        BigDecimal factor = BigDecimal.ONE.subtract(circuitPct.movePointLeft(2));
        return Money.toTick(prevClose.multiply(factor));
    }

    public synchronized BigDecimal circuitHigh() {
        BigDecimal factor = BigDecimal.ONE.add(circuitPct.movePointLeft(2));
        return Money.toTick(prevClose.multiply(factor));
    }

    /** UPPER / LOWER when the price sits on a circuit limit, else null. */
    public synchronized String atCircuit() {
        if (ltp.compareTo(circuitHigh()) >= 0) return "UPPER";
        if (ltp.compareTo(circuitLow()) <= 0) return "LOWER";
        return null;
    }

    public synchronized double exact() { return exact; }
    public synchronized double dayBias() { return dayBias; }

    public synchronized Snapshot snapshot() {
        BigDecimal change = ltp.subtract(prevClose);
        BigDecimal pct = prevClose.signum() == 0 ? BigDecimal.ZERO
                : change.multiply(BigDecimal.valueOf(100)).divide(prevClose, 2, RoundingMode.HALF_UP);
        return new Snapshot(companyId, symbol, name, sector, logoColor, status, haltReason, volatility, circuitPct,
                totalShares, faceValue, ltp, open, high, low, prevClose, volume, turnover.setScale(2, RoundingMode.HALF_UP),
                change, pct, circuitLow(), circuitHigh());
    }
}
