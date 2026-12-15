package com.marketx.market.engine;

import com.marketx.common.util.Ist;
import com.marketx.common.util.Money;
import com.marketx.market.domain.Candle;
import com.marketx.market.domain.Company;
import com.marketx.market.domain.DailyPrice;
import com.marketx.market.repo.CandleRepository;
import com.marketx.market.repo.CompanyRepository;
import com.marketx.market.repo.DailyPriceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Runs once at startup:
 *  1. generates ~1 year of daily price history for listed stocks that have none (so charts work on day one),
 *  2. loads every listed stock into the price engine, restoring today's session from Redis after a restart,
 *  3. on a fresh ALWAYS_OPEN day, back-fills a few hours of one-minute candles so the 1D chart is not empty.
 */
@Component
public class MarketBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(MarketBootstrap.class);
    private static final int HISTORY_DAYS = 260;

    private final CompanyRepository companies;
    private final DailyPriceRepository dailyPrices;
    private final CandleRepository candleRepo;
    private final PriceEngine engine;
    private final MarketClock clock;
    private final TransactionTemplate tx;
    private final Random random = new Random();

    public MarketBootstrap(CompanyRepository companies, DailyPriceRepository dailyPrices, CandleRepository candleRepo,
                           PriceEngine engine, MarketClock clock, TransactionTemplate tx) {
        this.companies = companies;
        this.dailyPrices = dailyPrices;
        this.candleRepo = candleRepo;
        this.engine = engine;
        this.clock = clock;
        this.tx = tx;
    }

    @Override
    public void run(ApplicationArguments args) {
        LocalDate today = Ist.today();
        List<Company> tradable = companies.findByStatusIn(List.of("LISTED", "HALTED"));

        for (Company c : tradable) {
            if (dailyPrices.countByCompanyId(c.getId()) == 0 && c.getBasePrice() != null) {
                tx.executeWithoutResult(s -> dailyPrices.saveAll(generateHistory(c, today)));
            }
        }
        if (!tradable.isEmpty()) log.info("Price history ready for {} stocks", tradable.size());

        String status = clock.status();
        boolean trading = "OPEN".equals(status) || "PRE_OPEN".equals(status);
        boolean anyRestored = false;
        List<StockState> fresh = new ArrayList<>();

        for (Company c : tradable) {
            StockState s = toState(c);
            BigDecimal lastClose = dailyPrices.findFirstByCompanyIdOrderByTradeDateDesc(c.getId())
                    .map(DailyPrice::getClose).orElse(c.getBasePrice());
            if (engine.restoreFromCache(s, today)) {
                anyRestored = true;
            } else {
                s.startSession(lastClose, lastClose, 0);
                fresh.add(s);
            }
            engine.register(s);
        }

        if (trading) {
            if (anyRestored) {
                // resume today's session; stocks without a cached session open now with a small gap
                for (StockState s : fresh) s.startSession(s.snapshot().prevClose(), s.snapshot().ltp(), 0);
                engine.markReady(today, true);
            } else {
                engine.startDay(today);
                if (clock.mode() == MarketClock.Mode.ALWAYS_OPEN) backfillIntraday(today);
                engine.markReady(today, true);
            }
        } else {
            engine.markReady(today, false);
        }
    }

    public static StockState toState(Company c) {
        StockState s = new StockState(c.getId(), c.getSymbol());
        s.describe(c.getName(), c.getSector(), c.getLogoColor(), c.getStatus(), c.getHaltReason(),
                c.getVolatility(), c.getCircuitPct(), c.getTotalShares(), c.getFaceValue());
        return s;
    }

    /** Daily OHLCV for the last HISTORY_DAYS weekdays, ending just below the company's base price. */
    private List<DailyPrice> generateHistory(Company c, LocalDate today) {
        List<LocalDate> dates = new ArrayList<>();
        LocalDate d = today.minusDays(1);
        while (dates.size() < HISTORY_DAYS) {
            if (d.getDayOfWeek() != DayOfWeek.SATURDAY && d.getDayOfWeek() != DayOfWeek.SUNDAY) dates.add(d);
            d = d.minusDays(1);
        }
        Collections.reverse(dates);
        double vol = switch (c.getVolatility()) { case "LOW" -> 0.011; case "HIGH" -> 0.027; default -> 0.018; };
        double[] closes = new double[dates.size()];
        closes[closes.length - 1] = c.getBasePrice().doubleValue();
        for (int i = closes.length - 2; i >= 0; i--) {
            double r = 0.0005 + vol * random.nextGaussian();
            closes[i] = Math.max(1.0, closes[i + 1] / (1 + r));
        }
        List<DailyPrice> rows = new ArrayList<>(dates.size());
        double prev = closes[0] * (1 - 0.004);
        for (int i = 0; i < dates.size(); i++) {
            double close = closes[i];
            double open = prev * (1 + 0.006 * random.nextGaussian());
            double high = Math.max(open, close) * (1 + Math.abs(0.007 * random.nextGaussian()));
            double low = Math.min(open, close) * (1 - Math.abs(0.007 * random.nextGaussian()));
            long volume = 40_000 + (long) (random.nextDouble() * 1_500_000);
            DailyPrice p = new DailyPrice();
            p.setCompanyId(c.getId());
            p.setTradeDate(dates.get(i));
            p.setOpen(Money.toTick(BigDecimal.valueOf(open)));
            p.setHigh(Money.toTick(BigDecimal.valueOf(high)));
            p.setLow(Money.toTick(BigDecimal.valueOf(low)));
            p.setClose(Money.toTick(BigDecimal.valueOf(close)));
            p.setPrevClose(Money.toTick(BigDecimal.valueOf(prev)));
            p.setVolume(volume);
            p.setTurnover(Money.round(BigDecimal.valueOf(close * volume)));
            rows.add(p);
            prev = close;
        }
        return rows;
    }

    /** Creates up to 4 hours of one-minute candles leading to the current price. */
    private void backfillIntraday(LocalDate today) {
        Instant midnight = today.atStartOfDay(Ist.ZONE).toInstant();
        if (candleRepo.existsByBucketStartGreaterThanEqual(midnight)) return;
        Instant nowMinute = Instant.now().truncatedTo(ChronoUnit.MINUTES);
        int minutes = (int) Math.min(240, ChronoUnit.MINUTES.between(midnight, nowMinute));
        if (minutes < 15) return;

        List<Candle> all = new ArrayList<>();
        for (StockState s : engine.all()) {
            if (!"LISTED".equals(s.status())) continue;
            double sigma = 0.0011;
            double[] closes = new double[minutes];
            closes[minutes - 1] = s.snapshot().ltp().doubleValue();
            for (int i = minutes - 2; i >= 0; i--) closes[i] = closes[i + 1] / (1 + sigma * random.nextGaussian());
            BigDecimal dayHigh = null, dayLow = null, dayOpen = null;
            long dayVol = 0;
            double prev = closes[0];
            for (int i = 0; i < minutes; i++) {
                double open = prev, close = closes[i];
                double high = Math.max(open, close) * (1 + Math.abs(0.0004 * random.nextGaussian()));
                double low = Math.min(open, close) * (1 - Math.abs(0.0004 * random.nextGaussian()));
                Candle c = new Candle();
                c.setCompanyId(s.companyId());
                c.setBucketStart(nowMinute.minus(minutes - i, ChronoUnit.MINUTES));
                c.setOpen(Money.toTick(BigDecimal.valueOf(open)));
                c.setHigh(Money.toTick(BigDecimal.valueOf(high)));
                c.setLow(Money.toTick(BigDecimal.valueOf(low)));
                c.setClose(Money.toTick(BigDecimal.valueOf(close)));
                c.setVolume(500 + (long) (random.nextDouble() * 20_000));
                all.add(c);
                if (dayOpen == null) dayOpen = c.getOpen();
                dayHigh = dayHigh == null ? c.getHigh() : dayHigh.max(c.getHigh());
                dayLow = dayLow == null ? c.getLow() : dayLow.min(c.getLow());
                dayVol += c.getVolume();
                prev = close;
            }
            s.setDayRange(dayOpen, dayHigh, dayLow, dayVol);
        }
        tx.executeWithoutResult(st -> candleRepo.saveAll(all));
        log.info("Back-filled {} intraday candles", all.size());
    }
}
