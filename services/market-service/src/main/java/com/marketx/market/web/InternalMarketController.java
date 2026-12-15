package com.marketx.market.web;

import com.marketx.market.service.CompanyService;
import com.marketx.market.service.MarketService;
import com.marketx.market.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Used by Order, Portfolio, IPO and Integration services. */
@RestController
@RequestMapping("/internal")
public class InternalMarketController {

    private final MarketService market;
    private final CompanyService companies;

    public InternalMarketController(MarketService market, CompanyService companies) {
        this.market = market;
        this.companies = companies;
    }

    @GetMapping("/quotes/{symbol}")
    public InternalQuote quote(@PathVariable String symbol) {
        return market.internalQuote(symbol);
    }

    @GetMapping("/quotes")
    public List<InternalQuote> quotes(@RequestParam String symbols) {
        return market.internalQuotes(Arrays.asList(symbols.split(",")));
    }

    @GetMapping("/companies/{symbol}")
    public CompanyDto company(@PathVariable String symbol) {
        return companies.get(symbol);
    }

    @PostMapping("/companies")
    @ResponseStatus(HttpStatus.CREATED)
    public CompanyDto create(@Valid @RequestBody CreateCompanyRequest request) {
        return companies.create(request);
    }

    @GetMapping("/eod/summary")
    public List<EodRow> eod(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return market.eodSummary(date);
    }
}
