package com.marketx.market.engine;

import com.marketx.common.util.Ist;
import com.marketx.common.util.Money;
import com.marketx.market.domain.Candle;
import com.marketx.market.domain.DailyPrice;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The heart of the simulated exchange. Every second while the market is OPEN it moves the price of
 * every listed stock, updates candles, caches the latest values in Redis and pushes ticks to browsers
 * over STOMP. It also opens and closes trading days.
 */
@Component
public class PriceEngine {

    private static final Logger log = LoggerFactory.getLogger(PriceEngine.class);

    private final Map<String, StockState> states = new ConcurrentHashMap<>();
    private final CandleBuffer candles = new CandleBuffer();
    private final Random random = new Random();

    private final MarketClock clock;
    private final MarketPersistence persistence;
    private final SimpMessagingTemplate broker;
    private final StringRedisTemplate redis;

    private volatile boolean ready;
    private volatile LocalDate tradeDate;
    private volatile boolean sessionOpen;
    private volatile String lastStatus = "";

    public PriceEngine(MarketClock clock, MarketPersistence persistence, SimpMessagingTemplate broker,
                       StringRedisTemplate redis) {
        this.clock = clock;
        this.persistence = persistence;
        this.broker = broker;
        this.redis = redis;
    }

    // ------------------------------------------------------------------ setup (called by MarketBootstrap)

    public void register(StockState state) { states.put(state.symbol(), state); }

    public void markReady(LocalDate tradeDate, boolean sessionOpen) {
        this.tradeDate = tradeDate;
        this.sessionOpen = sessionOpen;
        this.ready = true;
        log.info("Price engine ready: {} stocks, trade date {}, session open {}", states.size(), tradeDate, sessionOpen);
    }

    public boolean isReady() { return ready; }

    // ------------------------------------------------------------------ main loop

    @Scheduled(fixedRate = 1000, initialDelay = 3000)
    public void tick() {
        if (!ready) return;
        try {
            String status = clock.status();
            manageSession(status);
            if (!status.equals(lastStatus)) {
                lastStatus = status;
                broker.convertAndSend("/topic/market-status", statusInfo());
            }
            if ("OPEN".equals(status) && sessionOpen) {
                generateTicks();
            }
        } catch (Exception e) {
            log.error("Tick failed", e);
        }
    }

    private void manageSession(String status) {
        LocalDate today = Ist.today();
        if (sessionOpen && !today.equals(tradeDate) && clock.mode() == MarketClock.Mode.ALWAYS_OPEN) {
            closeDay();                              // midnight IST rollover
        }
        if (sessionOpen && clock.pastCloseToday() && today.equals(tradeDate)
                && clock.override() != MarketClock.Override.OPEN) {
            closeDay();                              // 15:30 IST in REAL_HOURS mode
        }
        boolean shouldTrade = "OPEN".equals(status) || "PRE_OPEN".equals(status);
        if (shouldTrade && (!sessionOpen || !today.equals(tradeDate))) {
            if (sessionOpen) closeDay();
            startDay(today);
        }
    }

    private void generateTicks() {
        Instant now = Instant.now();
        List<Map<String, Object>> compact = new ArrayList<>(states.size());
        List<Candle> finished = new ArrayList<>();
        for (StockState s : states.values()) {
            if (!"LISTED".equals(s.status())) continue;
            long qty = s.step(random.nextGaussian(), random.nextDouble());
            StockState.Snapshot snap = s.snapshot();
            candles.add(s.companyId(), now, snap.ltp(), qty).ifPresent(finished::add);
            compact.add(compactTick(snap));
            broker.convertAndSend("/topic/prices/" + snap.symbol(), snap);
            cache(s, snap);
        }
        if (!finished.isEmpty()) persistence.saveCandles(finished);
        Map<String, Object> batch = new LinkedHashMap<>();
        batch.put("ts", now.toString());
        batch.put("ticks", compact);
        broker.convertAndSend("/topic/prices", batch);
    }

    private static Map<String, Object> compactTick(StockState.Snapshot s) {
        Map<String, Object> m = new HashMap<>();
        m.put("s", s.symbol());
        m.put("p", s.ltp());
        m.put("c", s.change());
        m.put("cp", s.changePct());
        m.put("v", s.volume());
        m.put("h", s.high());
        m.put("l", s.low());
        m.put("o", s.open());
        return m;
    }

    // ------------------------------------------------------------------ trading days

    /** Opens a new session for every stock: previous close carries over and a small gap is applied. */
    public synchronized void startDay(LocalDate date) {
        for (StockState s : states.values()) {
            BigDecimal prev = s.snapshot().ltp();
            double gap = (random.nextDouble() * 2 - 1) * 0.01;         // +/- 1% opening gap
            double bias = (random.nextDouble() * 2 - 1) * 0.015;       // the day's drift target
            BigDecimal open = Money.toTick(prev.multiply(BigDecimal.valueOf(1 + gap)));
            s.startSession(prev, open, bias);
            cache(s, s.snapshot());
        }
        tradeDate = date;
        sessionOpen = true;
        log.info("Trading session started for {}", date);
        broker.convertAndSend("/topic/market-status", statusInfo());
    }

    /** Writes the day's OHLCV, publishes market.closed and ends the session. */
    public synchronized void closeDay() {
        if (!sessionOpen) return;
        persistence.saveCandles(candles.drain());
        List<DailyPrice> rows = new ArrayList<>();
        for (StockState s : states.values()) {
            if ("UNLISTED".equals(s.status())) continue;
            StockState.Snapshot snap = s.snapshot();
            DailyPrice d = new DailyPrice();
            d.setCompanyId(s.companyId());
            d.setTradeDate(tradeDate);
            d.setOpen(snap.open());
            d.setHigh(snap.high());
            d.setLow(snap.low());
            d.setClose(snap.ltp());
            d.setPrevClose(snap.prevClose());
            d.setVolume(snap.volume());
            d.setTurnover(snap.turnover());
            rows.add(d);
        }
        persistence.closeDay(tradeDate, rows);
        sessionOpen = false;
        log.info("End of day completed for {} ({} stocks)", tradeDate, rows.size());
        broker.convertAndSend("/topic/market-status", statusInfo());
    }

    /** Admin "run EOD now": closes the current session and immediately starts a fresh one. */
    public synchronized void runEodNow() {
        if (!sessionOpen) startDay(Ist.today());
        closeDay();
        String status = clock.status();
        if ("OPEN".equals(status) || "PRE_OPEN".equals(status)) startDay(Ist.today());
    }

    // ------------------------------------------------------------------ queries and updates

    public Optional<StockState> state(String symbol) { return Optional.ofNullable(states.get(symbol)); }

    public Collection<StockState> all() { return states.values(); }

    public Optional<Candle> currentCandle(long companyId) { return candles.current(companyId); }

    public void addVolume(String symbol, long qty, BigDecimal price) {
        StockState s = states.get(symbol);
        if (s != null) s.addTrade(qty, price);
    }

    public Map<String, Object> statusInfo() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("status", clock.status());
        m.put("mode", clock.mode().name());
        m.put("override", clock.override().name());
        m.put("tradeDate", tradeDate == null ? Ist.today().toString() : tradeDate.toString());
        m.put("sessionOpen", sessionOpen);
        var next = clock.nextOpen();
        m.put("nextOpen", next == null ? null : next.toInstant().toString());
        m.put("serverTime", Instant.now().toString());
        return m;
    }

    public LocalDate tradeDate() { return tradeDate; }
    public boolean sessionOpen() { return sessionOpen; }

    // ------------------------------------------------------------------ Redis cache

    private void cache(StockState s, StockState.Snapshot snap) {
        try {
            Map<String, String> h = new HashMap<>();
            h.put("tradeDate", String.valueOf(tradeDate));
            h.put("ltp", snap.ltp().toPlainString());
            h.put("exact", String.valueOf(s.exact()));
            h.put("open", snap.open().toPlainString());
            h.put("high", snap.high().toPlainString());
            h.put("low", snap.low().toPlainString());
            h.put("prevClose", snap.prevClose().toPlainString());
            h.put("volume", String.valueOf(snap.volume()));
            h.put("turnover", snap.turnover().toPlainString());
            h.put("dayBias", String.valueOf(s.dayBias()));
            redis.opsForHash().putAll("mx:day:" + snap.symbol(), h);
            redis.opsForValue().set("mx:ltp:" + snap.symbol(), snap.ltp().toPlainString());
        } catch (Exception e) {
            log.debug("Redis unavailable: {}", e.getMessage());
        }
    }

    /** Reads a previously cached session for this stock, if it belongs to the given trade date. */
    public boolean restoreFromCache(StockState s, LocalDate date) {
        try {
            Map<Object, Object> h = redis.opsForHash().entries("mx:day:" + s.symbol());
            if (h.isEmpty() || !date.toString().equals(h.get("tradeDate"))) return false;
            s.restore(dec(h, "prevClose"), dec(h, "open"), dec(h, "high"), dec(h, "low"), dec(h, "ltp"),
                    Double.parseDouble((String) h.get("exact")), Long.parseLong((String) h.get("volume")),
                    dec(h, "turnover"), Double.parseDouble((String) h.get("dayBias")));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static BigDecimal dec(Map<Object, Object> h, String key) {
        return new BigDecimal((String) h.get(key));
    }

    @Scheduled(cron = "0 30 2 * * *")
    public void purgeOldCandles() {
        persistence.purgeCandlesBefore(Instant.now().minus(30, ChronoUnit.DAYS));
    }
}
