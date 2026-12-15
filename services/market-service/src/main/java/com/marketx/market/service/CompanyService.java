package com.marketx.market.service;

import com.marketx.common.error.ApiException;
import com.marketx.common.util.Ist;
import com.marketx.common.util.Money;
import com.marketx.market.domain.Company;
import com.marketx.market.domain.MarketHoliday;
import com.marketx.market.engine.MarketBootstrap;
import com.marketx.market.engine.MarketClock;
import com.marketx.market.engine.PriceEngine;
import com.marketx.market.engine.StockState;
import com.marketx.market.repo.CompanyRepository;
import com.marketx.market.repo.HolidayRepository;
import com.marketx.market.web.Dtos.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Exchange-admin operations: company master, listing, settings, halts and the holiday calendar. */
@Service
public class CompanyService {

    private static final Logger log = LoggerFactory.getLogger(CompanyService.class);
    private static final Set<BigDecimal> CIRCUITS = Set.of(new BigDecimal("5"), new BigDecimal("10"), new BigDecimal("20"));
    private static final String[] COLORS = {"#2962FF", "#00897B", "#8E24AA", "#F4511E", "#3949AB", "#C0CA33", "#D81B60", "#00ACC1"};

    private final CompanyRepository companies;
    private final HolidayRepository holidays;
    private final PriceEngine engine;
    private final MarketClock clock;

    public CompanyService(CompanyRepository companies, HolidayRepository holidays, PriceEngine engine, MarketClock clock) {
        this.companies = companies;
        this.holidays = holidays;
        this.engine = engine;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CompanyDto> list(String status) {
        List<Company> rows = status == null || status.isBlank()
                ? companies.findAllByOrderBySymbol() : companies.findByStatusOrderBySymbol(status.toUpperCase());
        return rows.stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public CompanyDto get(String symbol) {
        return toDto(find(symbol));
    }

    @Transactional
    public CompanyDto create(CreateCompanyRequest req) {
        String symbol = req.symbol().toUpperCase();
        if (companies.existsBySymbol(symbol)) throw ApiException.conflict("SYMBOL_TAKEN", "Symbol " + symbol + " already exists");
        String sector = req.sector().toUpperCase();
        if (!MarketService.SECTORS.contains(sector)) throw ApiException.badRequest("VALIDATION_FAILED", "Unknown sector " + req.sector());
        Company c = new Company();
        c.setSymbol(symbol);
        c.setName(req.name().trim());
        c.setSector(sector);
        c.setFaceValue(req.faceValue());
        c.setTotalShares(req.totalShares());
        c.setDescription(req.description());
        c.setLogoColor(req.logoColor() != null ? req.logoColor() : COLORS[Math.abs(symbol.hashCode()) % COLORS.length]);
        c.setStatus("UNLISTED");
        c.setCreatedAt(Instant.now());
        c.setUpdatedAt(Instant.now());
        return toDto(companies.save(c));
    }

    @Transactional
    public CompanyDto update(String symbol, UpdateCompanyRequest req) {
        Company c = find(symbol);
        if (req.name() != null && !req.name().isBlank()) c.setName(req.name().trim());
        if (req.sector() != null && !req.sector().isBlank()) {
            String sector = req.sector().toUpperCase();
            if (!MarketService.SECTORS.contains(sector)) throw ApiException.badRequest("VALIDATION_FAILED", "Unknown sector");
            c.setSector(sector);
        }
        if (req.description() != null) c.setDescription(req.description());
        if (req.logoColor() != null) c.setLogoColor(req.logoColor());
        c.setUpdatedAt(Instant.now());
        engine.state(c.getSymbol()).ifPresent(s -> s.describe(c.getName(), c.getSector(), c.getLogoColor(), c.getStatus(),
                c.getHaltReason(), c.getVolatility(), c.getCircuitPct(), c.getTotalShares(), c.getFaceValue()));
        return toDto(c);
    }

    /** Direct listing without an IPO (used for seeding or admin testing). */
    @Transactional
    public CompanyDto list(String symbol, BigDecimal price) {
        Company c = find(symbol);
        if (!"UNLISTED".equals(c.getStatus())) throw ApiException.unprocessable("COMPANY_NOT_UNLISTED", "Company is already listed");
        BigDecimal p = Money.toTick(price);
        goLive(c, p, p);
        return toDto(c);
    }

    /** Called for ipo.listed: the stock starts trading at the listing price; change is measured from the issue price. */
    @Transactional
    public void listFromIpo(String symbol, BigDecimal issuePrice, BigDecimal listingPrice) {
        Company c = companies.findBySymbol(symbol).orElse(null);
        if (c == null) {
            log.warn("ipo.listed for unknown company {}", symbol);
            return;
        }
        if (!"UNLISTED".equals(c.getStatus())) return;
        goLive(c, Money.toTick(issuePrice), Money.toTick(listingPrice));
        log.info("{} listed at {} (issue price {})", symbol, listingPrice, issuePrice);
    }

    private void goLive(Company c, BigDecimal prevClose, BigDecimal open) {
        c.setStatus("LISTED");
        c.setBasePrice(open);
        c.setListedOn(Ist.today());
        c.setUpdatedAt(Instant.now());
        StockState s = MarketBootstrap.toState(c);
        s.startSession(prevClose, open, 0);
        engine.register(s);
    }

    @Transactional
    public CompanyDto settings(String symbol, SettingsRequest req) {
        Company c = find(symbol);
        if (CIRCUITS.stream().noneMatch(x -> x.compareTo(req.circuitPct()) == 0)) {
            throw ApiException.badRequest("VALIDATION_FAILED", "Circuit limit must be 5, 10 or 20 percent");
        }
        c.setVolatility(req.volatility());
        c.setCircuitPct(req.circuitPct().setScale(2));
        c.setUpdatedAt(Instant.now());
        engine.state(c.getSymbol()).ifPresent(s -> s.setSettings(c.getVolatility(), c.getCircuitPct()));
        return toDto(c);
    }

    @Transactional
    public CompanyDto halt(String symbol, String reason) {
        Company c = find(symbol);
        if (!"LISTED".equals(c.getStatus())) throw ApiException.unprocessable("STOCK_NOT_TRADABLE", "Only listed stocks can be halted");
        c.setStatus("HALTED");
        c.setHaltReason(reason);
        c.setUpdatedAt(Instant.now());
        engine.state(c.getSymbol()).ifPresent(s -> s.setStatus("HALTED", reason));
        return toDto(c);
    }

    @Transactional
    public CompanyDto resume(String symbol) {
        Company c = find(symbol);
        if (!"HALTED".equals(c.getStatus())) throw ApiException.unprocessable("STOCK_NOT_HALTED", "Stock is not halted");
        c.setStatus("LISTED");
        c.setHaltReason(null);
        c.setUpdatedAt(Instant.now());
        engine.state(c.getSymbol()).ifPresent(s -> s.setStatus("LISTED", null));
        return toDto(c);
    }

    @Transactional(readOnly = true)
    public List<MarketHoliday> holidays() {
        return holidays.findByDateGreaterThanEqualOrderByDateAsc(Ist.today().minusDays(30));
    }

    @Transactional
    public MarketHoliday addHoliday(HolidayRequest req) {
        MarketHoliday h = new MarketHoliday();
        h.setDate(req.date());
        h.setName(req.name());
        holidays.save(h);
        clock.refreshHolidays();
        return h;
    }

    @Transactional
    public void deleteHoliday(LocalDate date) {
        holidays.deleteById(date);
        clock.refreshHolidays();
    }

    private Company find(String symbol) {
        return companies.findBySymbol(symbol.toUpperCase())
                .orElseThrow(() -> ApiException.notFound("STOCK_NOT_FOUND", "No company " + symbol));
    }

    private CompanyDto toDto(Company c) {
        BigDecimal ltp = engine.state(c.getSymbol()).map(s -> s.snapshot().ltp()).orElse(null);
        return new CompanyDto(c.getId(), c.getSymbol(), c.getName(), c.getSector(), c.getFaceValue(), c.getTotalShares(),
                c.getDescription(), c.getLogoColor(), c.getStatus(), c.getBasePrice(), c.getVolatility(), c.getCircuitPct(),
                c.getHaltReason(), c.getListedOn(), ltp);
    }
}
