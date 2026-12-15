package com.marketx.market.web;

import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.market.domain.MarketHoliday;
import com.marketx.market.engine.MarketClock;
import com.marketx.market.engine.PriceEngine;
import com.marketx.market.service.CompanyService;
import com.marketx.market.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminMarketController {

    private final CompanyService companies;
    private final PriceEngine engine;
    private final MarketClock clock;

    public AdminMarketController(CompanyService companies, PriceEngine engine, MarketClock clock) {
        this.companies = companies;
        this.engine = engine;
        this.clock = clock;
    }

    // ---------------------------------------------------------------- companies

    @GetMapping("/companies")
    public List<CompanyDto> list(@CurrentUser AuthUser admin, @RequestParam(required = false) String status) {
        admin.requireAdmin();
        return companies.list(status);
    }

    @PostMapping("/companies")
    @ResponseStatus(HttpStatus.CREATED)
    public CompanyDto create(@CurrentUser AuthUser admin, @Valid @RequestBody CreateCompanyRequest request) {
        admin.requireAdmin();
        return companies.create(request);
    }

    @PatchMapping("/companies/{symbol}")
    public CompanyDto update(@CurrentUser AuthUser admin, @PathVariable String symbol,
                             @Valid @RequestBody UpdateCompanyRequest request) {
        admin.requireAdmin();
        return companies.update(symbol, request);
    }

    @PostMapping("/companies/{symbol}/list")
    public CompanyDto listDirect(@CurrentUser AuthUser admin, @PathVariable String symbol,
                                 @Valid @RequestBody ListRequest request) {
        admin.requireAdmin();
        return companies.list(symbol, request.price());
    }

    @PutMapping("/companies/{symbol}/settings")
    public CompanyDto settings(@CurrentUser AuthUser admin, @PathVariable String symbol,
                               @Valid @RequestBody SettingsRequest request) {
        admin.requireAdmin();
        return companies.settings(symbol, request);
    }

    @PostMapping("/companies/{symbol}/halt")
    public CompanyDto halt(@CurrentUser AuthUser admin, @PathVariable String symbol,
                           @Valid @RequestBody HaltRequest request) {
        admin.requireAdmin();
        return companies.halt(symbol, request.reason());
    }

    @PostMapping("/companies/{symbol}/resume")
    public CompanyDto resume(@CurrentUser AuthUser admin, @PathVariable String symbol) {
        admin.requireAdmin();
        return companies.resume(symbol);
    }

    // ---------------------------------------------------------------- holidays

    @GetMapping("/holidays")
    public List<MarketHoliday> holidays(@CurrentUser AuthUser admin) {
        admin.requireAdmin();
        return companies.holidays();
    }

    @PostMapping("/holidays")
    @ResponseStatus(HttpStatus.CREATED)
    public MarketHoliday addHoliday(@CurrentUser AuthUser admin, @Valid @RequestBody HolidayRequest request) {
        admin.requireAdmin();
        return companies.addHoliday(request);
    }

    @DeleteMapping("/holidays/{date}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteHoliday(@CurrentUser AuthUser admin,
                              @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        admin.requireAdmin();
        companies.deleteHoliday(date);
    }

    // ---------------------------------------------------------------- market controls (testing)

    @PostMapping("/market/force-open")
    public Map<String, Object> forceOpen(@CurrentUser AuthUser admin) {
        admin.requireAdmin();
        clock.setOverride(MarketClock.Override.OPEN);
        return engine.statusInfo();
    }

    @PostMapping("/market/force-close")
    public Map<String, Object> forceClose(@CurrentUser AuthUser admin) {
        admin.requireAdmin();
        clock.setOverride(MarketClock.Override.CLOSED);
        return engine.statusInfo();
    }

    @PostMapping("/market/clear-override")
    public Map<String, Object> clearOverride(@CurrentUser AuthUser admin) {
        admin.requireAdmin();
        clock.setOverride(MarketClock.Override.NONE);
        return engine.statusInfo();
    }

    /** Runs end-of-day now: writes daily prices, publishes market.closed (Camel builds the reports). */
    @PostMapping("/market/eod")
    public Map<String, Object> eod(@CurrentUser AuthUser admin) {
        admin.requireAdmin();
        engine.runEodNow();
        return engine.statusInfo();
    }
}
