package com.marketx.portfolio.web;

import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.common.web.PageResponse;
import com.marketx.portfolio.service.PortfolioService;
import com.marketx.portfolio.service.WatchlistService;
import com.marketx.portfolio.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class PortfolioController {

    private final PortfolioService portfolio;
    private final WatchlistService watchlists;

    public PortfolioController(PortfolioService portfolio, WatchlistService watchlists) {
        this.portfolio = portfolio;
        this.watchlists = watchlists;
    }

    @GetMapping("/api/v1/portfolio/summary")
    public Summary summary(@CurrentUser AuthUser user) {
        return portfolio.summary(user.id());
    }

    @GetMapping("/api/v1/portfolio/holdings")
    public HoldingsResponse holdings(@CurrentUser AuthUser user) {
        return portfolio.holdings(user.id());
    }

    @GetMapping("/api/v1/portfolio/holdings/{symbol}")
    public HoldingDetail holding(@CurrentUser AuthUser user, @PathVariable String symbol) {
        return portfolio.holding(user.id(), symbol);
    }

    @GetMapping("/api/v1/portfolio/realized")
    public PageResponse<RealizedDto> realized(@CurrentUser AuthUser user,
                                              @RequestParam(required = false) String fy,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size) {
        return portfolio.realized(user.id(), fy, page, size);
    }

    @GetMapping("/api/v1/portfolio/allocation")
    public List<AllocationDto> allocation(@CurrentUser AuthUser user) {
        return portfolio.allocation(user.id());
    }

    // ---------------------------------------------------------------- watchlists

    @GetMapping("/api/v1/watchlists")
    public List<WatchlistDto> watchlists(@CurrentUser AuthUser user) {
        watchlists.ensureDefault(user.id());
        return watchlists.all(user.id());
    }

    @PostMapping("/api/v1/watchlists")
    @ResponseStatus(HttpStatus.CREATED)
    public List<WatchlistDto> create(@CurrentUser AuthUser user, @Valid @RequestBody CreateWatchlist request) {
        return watchlists.create(user.id(), request.name());
    }

    @PatchMapping("/api/v1/watchlists/{id}")
    public List<WatchlistDto> update(@CurrentUser AuthUser user, @PathVariable Long id,
                                     @Valid @RequestBody UpdateWatchlist request) {
        return watchlists.update(user.id(), id, request);
    }

    @DeleteMapping("/api/v1/watchlists/{id}")
    public List<WatchlistDto> delete(@CurrentUser AuthUser user, @PathVariable Long id) {
        return watchlists.delete(user.id(), id);
    }

    @PostMapping("/api/v1/watchlists/{id}/items")
    public List<WatchlistDto> addItem(@CurrentUser AuthUser user, @PathVariable Long id,
                                      @Valid @RequestBody AddSymbol request) {
        return watchlists.addItem(user.id(), id, request.symbol());
    }

    @DeleteMapping("/api/v1/watchlists/{id}/items/{symbol}")
    public List<WatchlistDto> removeItem(@CurrentUser AuthUser user, @PathVariable Long id, @PathVariable String symbol) {
        return watchlists.removeItem(user.id(), id, symbol);
    }

    // ---------------------------------------------------------------- internal (Order service)

    @PostMapping("/internal/locks")
    @ResponseStatus(HttpStatus.CREATED)
    public void lock(@Valid @RequestBody LockRequest request) {
        portfolio.lock(request.userId(), request.symbol(), request.quantity(), request.reference());
    }

    @PostMapping("/internal/locks/{reference}/release")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void release(@PathVariable String reference) {
        portfolio.releaseLock(reference);
    }

    @GetMapping("/internal/holdings/{userId}/{symbol}")
    public HoldingView view(@PathVariable Long userId, @PathVariable String symbol) {
        return portfolio.view(userId, symbol);
    }
}
