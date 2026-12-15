package com.marketx.market.engine;

import com.marketx.market.domain.Candle;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/** Builds one-minute candles from ticks; finished candles are handed back for saving. */
public class CandleBuffer {

    private final Map<Long, Candle> current = new ConcurrentHashMap<>();

    /** Adds a tick; returns the candle that just finished, if the minute rolled over. */
    public Optional<Candle> add(long companyId, Instant at, BigDecimal price, long qty) {
        Instant bucket = at.truncatedTo(ChronoUnit.MINUTES);
        Candle c = current.get(companyId);
        Candle finished = null;
        if (c != null && !c.getBucketStart().equals(bucket)) {
            finished = c;
            c = null;
        }
        if (c == null) {
            c = new Candle();
            c.setCompanyId(companyId);
            c.setBucketStart(bucket);
            c.setOpen(price);
            c.setHigh(price);
            c.setLow(price);
            c.setClose(price);
            c.setVolume(0);
            current.put(companyId, c);
        }
        if (price.compareTo(c.getHigh()) > 0) c.setHigh(price);
        if (price.compareTo(c.getLow()) < 0) c.setLow(price);
        c.setClose(price);
        c.setVolume(c.getVolume() + qty);
        return Optional.ofNullable(finished);
    }

    public Optional<Candle> current(long companyId) {
        return Optional.ofNullable(current.get(companyId));
    }

    /** Removes and returns every open candle (used at end of day). */
    public List<Candle> drain() {
        List<Candle> all = new ArrayList<>(current.values());
        current.clear();
        return all;
    }
}
