package com.marketx.market.service;

import com.marketx.common.error.ApiException;
import com.marketx.common.util.Ist;
import com.marketx.common.web.PageResponse;
import com.marketx.market.domain.Candle;
import com.marketx.market.domain.Company;
import com.marketx.market.domain.DailyPrice;
import com.marketx.market.engine.MarketClock;
import com.marketx.market.engine.PriceEngine;
import com.marketx.market.engine.StockState;
import com.marketx.market.repo.CandleRepository;
import com.marketx.market.repo.CompanyRepository;
import com.marketx.market.repo.DailyPriceRepository;
import com.marketx.market.web.Dtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Read side of the market: quotes, lists, detail pages and charts. */
@Service
public class MarketService {

    public static final List<String> SECTORS =
            List.of("IT", "BANKING", "PHARMA", "AUTO", "ENERGY", "FMCG", "METALS", "TELECOM");

    private final PriceEngine engine;
    private final MarketClock clock;
    private final CompanyRepository companies;
    private final DailyPriceRepository dailyPrices;
    private final CandleRepository candles;

    public MarketService(PriceEngine engine, MarketClock clock, CompanyRepository companies,
                         DailyPriceRepository dailyPrices, CandleRepository candles) {
        this.engine = engine;
        this.clock = clock;
        this.companies = companies;
        this.dailyPrices = dailyPrices;
        this.candles = candles;
    }

    public Map<String, Object> status() { return engine.statusInfo(); }

    public PageResponse<StockQuote> list(String q, String sector, String sort, String dir, int page, int size) {
        String query = q == null ? "" : q.trim().toUpperCase();
        Comparator<StockQuote> cmp = switch (sort == null ? "name" : sort) {
            case "ltp" -> Comparator.comparing(StockQuote::ltp);
            case "changePct" -> Comparator.comparing(StockQuote::changePct);
            case "volume" -> Comparator.comparingLong(StockQuote::volume);
            case "symbol" -> Comparator.comparing(StockQuote::symbol);
            default -> Comparator.comparing(StockQuote::name);
        };
        if ("desc".equalsIgnoreCase(dir)) cmp = cmp.reversed();
        List<StockQuote> all = engine.all().stream()
                .map(s -> quote(s.snapshot()))
                .filter(x -> query.isEmpty() || x.symbol().contains(query) || x.name().toUpperCase().contains(query))
                .filter(x -> sector == null || sector.isBlank() || x.sector().equalsIgnoreCase(sector))
                .sorted(cmp)
                .toList();
        size = Math.max(1, Math.min(size, 100));
        int from = Math.min(page * size, all.size());
        int to = Math.min(from + size, all.size());
        return new PageResponse<>(all.subList(from, to), page, size, all.size(), (all.size() + size - 1) / size);
    }

    @Transactional(readOnly = true)
    public StockDetail detail(String symbol) {
        StockState state = engine.state(symbol.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("STOCK_NOT_FOUND", "No listed stock " + symbol));
        StockState.Snapshot s = state.snapshot();
        Company c = companies.findBySymbol(s.symbol()).orElseThrow();
        LocalDate yearAgo = Ist.today().minusDays(365);
        BigDecimal hi = dailyPrices.maxHigh(c.getId(), yearAgo);
        BigDecimal lo = dailyPrices.minLow(c.getId(), yearAgo);
        hi = hi == null ? s.high() : hi.max(s.high());
        lo = lo == null ? s.low() : lo.min(s.low());
        return new StockDetail(s.symbol(), s.name(), s.sector(), s.logoColor(), s.status(), s.haltReason(),
                c.getDescription(), s.faceValue(), s.totalShares(), s.ltp().multiply(BigDecimal.valueOf(s.totalShares())),
                s.ltp(), s.change(), s.changePct(), s.open(), s.high(), s.low(), s.prevClose(), s.volume(), s.turnover(),
                s.circuitLow(), s.circuitHigh(), hi, lo, s.volatility(), s.circuitPct(), c.getListedOn(),
                clock.status(), Instant.now());
    }

    public Movers movers(int n) {
        List<StockQuote> listed = engine.all().stream().filter(s -> "LISTED".equals(s.status()))
                .map(s -> quote(s.snapshot())).toList();
        List<StockQuote> gainers = listed.stream().sorted(Comparator.comparing(StockQuote::changePct).reversed()).limit(n).toList();
        List<StockQuote> losers = listed.stream().sorted(Comparator.comparing(StockQuote::changePct)).limit(n).toList();
        List<StockQuote> active = listed.stream().sorted(Comparator.comparingLong(StockQuote::volume).reversed()).limit(n).toList();
        return new Movers(gainers, losers, active);
    }

    /**
     * 1D = one-minute candles since IST midnight (plus the candle being built now);
     * 1M / 6M / 1Y = daily candles (plus today's live bar). Times are epoch seconds (UTC).
     */
    @Transactional(readOnly = true)
    public CandleSeries candles(String symbol, String range) {
        StockState state = engine.state(symbol.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("STOCK_NOT_FOUND", "No listed stock " + symbol));
        List<CandleDto> out = new ArrayList<>();
        String r = range == null ? "1D" : range.toUpperCase();
        if (r.equals("1D")) {
            Instant from = Ist.today().atStartOfDay(Ist.ZONE).toInstant();
            for (Candle c : candles.findByCompanyIdAndBucketStartGreaterThanEqualOrderByBucketStartAsc(state.companyId(), from)) {
                out.add(new CandleDto(c.getBucketStart().getEpochSecond(), c.getOpen(), c.getHigh(), c.getLow(), c.getClose(), c.getVolume()));
            }
            engine.currentCandle(state.companyId()).ifPresent(c -> {
                if (out.isEmpty() || out.get(out.size() - 1).t() < c.getBucketStart().getEpochSecond()) {
                    out.add(new CandleDto(c.getBucketStart().getEpochSecond(), c.getOpen(), c.getHigh(), c.getLow(), c.getClose(), c.getVolume()));
                }
            });
            return new CandleSeries(state.symbol(), r, "1m", out);
        }
        int days = switch (r) { case "1M" -> 31; case "6M" -> 183; default -> 366; };
        LocalDate from = Ist.today().minusDays(days);
        for (DailyPrice d : dailyPrices.findByCompanyIdAndTradeDateGreaterThanEqualOrderByTradeDateAsc(state.companyId(), from)) {
            out.add(new CandleDto(d.getTradeDate().atStartOfDay().toEpochSecond(ZoneOffset.UTC),
                    d.getOpen(), d.getHigh(), d.getLow(), d.getClose(), d.getVolume()));
        }
        if (engine.sessionOpen() && engine.tradeDate() != null) {
            long t = engine.tradeDate().atStartOfDay().toEpochSecond(ZoneOffset.UTC);
            StockState.Snapshot s = state.snapshot();
            if (out.isEmpty() || out.get(out.size() - 1).t() < t) {
                out.add(new CandleDto(t, s.open(), s.high(), s.low(), s.ltp(), s.volume()));
            }
        }
        return new CandleSeries(state.symbol(), r, "1d", out);
    }

    public InternalQuote internalQuote(String symbol) {
        StockState state = engine.state(symbol.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("STOCK_NOT_FOUND", "No listed stock " + symbol));
        StockState.Snapshot s = state.snapshot();
        return new InternalQuote(s.symbol(), s.name(), s.sector(), s.status(), s.ltp(), s.prevClose(),
                engine.sessionOpen() ? clock.status() : "CLOSED", s.circuitLow(), s.circuitHigh(),
                state.atCircuit(), Instant.now());
    }

    public List<InternalQuote> internalQuotes(List<String> symbols) {
        return symbols.stream().map(String::trim).filter(x -> !x.isEmpty()).distinct()
                .map(String::toUpperCase)
                .filter(x -> engine.state(x).isPresent())
                .map(this::internalQuote).toList();
    }

    /** End-of-day rows for the bhavcopy: stored daily prices, or the live session if not closed yet. */
    @Transactional(readOnly = true)
    public List<EodRow> eodSummary(LocalDate date) {
        Map<Long, Company> byId = companies.findAll().stream().collect(Collectors.toMap(Company::getId, Function.identity()));
        List<DailyPrice> rows = dailyPrices.findByTradeDate(date);
        if (!rows.isEmpty()) {
            return rows.stream().filter(d -> byId.containsKey(d.getCompanyId()))
                    .map(d -> new EodRow(byId.get(d.getCompanyId()).getSymbol(), byId.get(d.getCompanyId()).getName(), "EQ",
                            d.getOpen(), d.getHigh(), d.getLow(), d.getClose(), d.getPrevClose(), d.getVolume(), d.getTurnover()))
                    .sorted(Comparator.comparing(EodRow::symbol)).toList();
        }
        if (!date.equals(engine.tradeDate())) return List.of();
        return engine.all().stream().map(StockState::snapshot)
                .map(s -> new EodRow(s.symbol(), s.name(), "EQ", s.open(), s.high(), s.low(), s.ltp(), s.prevClose(), s.volume(), s.turnover()))
                .sorted(Comparator.comparing(EodRow::symbol)).toList();
    }

    public StockQuote quote(StockState.Snapshot s) {
        return new StockQuote(s.symbol(), s.name(), s.sector(), s.logoColor(), s.status(), s.ltp(), s.change(),
                s.changePct(), s.open(), s.high(), s.low(), s.prevClose(), s.volume());
    }
}
