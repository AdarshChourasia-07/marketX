package com.marketx.market.engine;

import com.marketx.common.events.OutboxPublisher;
import com.marketx.common.events.Topics;
import com.marketx.market.domain.Candle;
import com.marketx.market.domain.DailyPrice;
import com.marketx.market.repo.CandleRepository;
import com.marketx.market.repo.DailyPriceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Transactional database writes for the price engine (kept separate so @Transactional applies). */
@Service
public class MarketPersistence {

    private final CandleRepository candles;
    private final DailyPriceRepository dailyPrices;
    private final OutboxPublisher outbox;

    public MarketPersistence(CandleRepository candles, DailyPriceRepository dailyPrices, OutboxPublisher outbox) {
        this.candles = candles;
        this.dailyPrices = dailyPrices;
        this.outbox = outbox;
    }

    @Transactional
    public void saveCandles(List<Candle> list) {
        if (!list.isEmpty()) candles.saveAll(list);
    }

    /** Writes the day's OHLCV for every stock and announces market.closed in the same transaction. */
    @Transactional
    public void closeDay(LocalDate tradeDate, List<DailyPrice> rows) {
        dailyPrices.saveAll(rows);
        outbox.publish(Topics.MARKET_CLOSED, "market", "market.closed",
                Map.of("tradeDate", tradeDate.toString(), "symbolCount", rows.size()));
    }

    @Transactional
    public void purgeCandlesBefore(Instant before) {
        candles.deleteOlderThan(before);
    }
}
