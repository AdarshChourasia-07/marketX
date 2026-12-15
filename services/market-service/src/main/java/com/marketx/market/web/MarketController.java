package com.marketx.market.web;

import com.marketx.common.web.PageResponse;
import com.marketx.market.service.MarketService;
import com.marketx.market.web.Dtos.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/market")
public class MarketController {

    private final MarketService market;

    public MarketController(MarketService market) {
        this.market = market;
    }

    @GetMapping("/status")
    public Map<String, Object> status() {
        return market.status();
    }

    @GetMapping("/stocks")
    public PageResponse<StockQuote> stocks(@RequestParam(required = false) String q,
                                           @RequestParam(required = false) String sector,
                                           @RequestParam(defaultValue = "name") String sort,
                                           @RequestParam(defaultValue = "asc") String dir,
                                           @RequestParam(defaultValue = "0") int page,
                                           @RequestParam(defaultValue = "50") int size) {
        return market.list(q, sector, sort, dir, page, size);
    }

    @GetMapping("/stocks/{symbol}")
    public StockDetail detail(@PathVariable String symbol) {
        return market.detail(symbol);
    }

    @GetMapping("/stocks/{symbol}/candles")
    public CandleSeries candles(@PathVariable String symbol, @RequestParam(defaultValue = "1D") String range) {
        return market.candles(symbol, range);
    }

    @GetMapping("/movers")
    public Movers movers(@RequestParam(defaultValue = "5") int limit) {
        return market.movers(Math.min(limit, 20));
    }

    @GetMapping("/sectors")
    public List<String> sectors() {
        return MarketService.SECTORS;
    }
}
