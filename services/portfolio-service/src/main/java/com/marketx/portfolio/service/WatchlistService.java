package com.marketx.portfolio.service;

import com.marketx.common.error.ApiException;
import com.marketx.portfolio.client.MarketClient;
import com.marketx.portfolio.domain.Watchlist;
import com.marketx.portfolio.domain.WatchlistItem;
import com.marketx.portfolio.repo.WatchlistItemRepository;
import com.marketx.portfolio.repo.WatchlistRepository;
import com.marketx.portfolio.web.Dtos.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class WatchlistService {

    static final int MAX_LISTS = 5;
    static final int MAX_ITEMS = 50;
    static final List<String> DEFAULT_SYMBOLS = List.of("MXTECH", "BHARATBK", "VELOCITY", "AYURGEN", "JODOTEL");

    private final WatchlistRepository lists;
    private final WatchlistItemRepository items;
    private final MarketClient market;

    public WatchlistService(WatchlistRepository lists, WatchlistItemRepository items, MarketClient market) {
        this.lists = lists;
        this.items = items;
        this.market = market;
    }

    @Transactional
    public void ensureDefault(Long userId) {
        if (lists.countByUserId(userId) > 0) return;
        Watchlist w = newList(userId, "My Watchlist", 0);
        int i = 0;
        for (String s : DEFAULT_SYMBOLS) addItemRow(w.getId(), s, i++);
    }

    @Transactional(readOnly = true)
    public List<WatchlistDto> all(Long userId) {
        List<Watchlist> mine = lists.findByUserIdOrderBySortOrderAscIdAsc(userId);
        List<List<WatchlistItem>> rows = new ArrayList<>();
        List<String> symbols = new ArrayList<>();
        for (Watchlist w : mine) {
            List<WatchlistItem> its = items.findByWatchlistIdOrderBySortOrderAsc(w.getId());
            rows.add(its);
            its.forEach(i -> symbols.add(i.getSymbol()));
        }
        Map<String, MarketClient.Quote> quotes = market.quotes(symbols.stream().distinct().toList());
        List<WatchlistDto> out = new ArrayList<>();
        for (int i = 0; i < mine.size(); i++) {
            out.add(new WatchlistDto(mine.get(i).getId(), mine.get(i).getName(),
                    rows.get(i).stream().map(it -> item(it.getSymbol(), quotes.get(it.getSymbol()))).toList()));
        }
        return out;
    }

    @Transactional
    public List<WatchlistDto> create(Long userId, String name) {
        if (lists.countByUserId(userId) >= MAX_LISTS) {
            throw ApiException.unprocessable("WATCHLIST_LIMIT_REACHED", "You can have up to 5 watchlists");
        }
        if (lists.existsByUserIdAndNameIgnoreCase(userId, name.trim())) {
            throw ApiException.conflict("WATCHLIST_NAME_TAKEN", "A watchlist with this name already exists");
        }
        newList(userId, name.trim(), (int) lists.countByUserId(userId));
        return all(userId);
    }

    @Transactional
    public List<WatchlistDto> update(Long userId, Long id, UpdateWatchlist req) {
        Watchlist w = own(userId, id);
        if (req.name() != null && !req.name().isBlank() && !req.name().trim().equalsIgnoreCase(w.getName())) {
            if (lists.existsByUserIdAndNameIgnoreCase(userId, req.name().trim())) {
                throw ApiException.conflict("WATCHLIST_NAME_TAKEN", "A watchlist with this name already exists");
            }
            w.setName(req.name().trim());
        }
        if (req.symbols() != null) {
            List<WatchlistItem> current = items.findByWatchlistIdOrderBySortOrderAsc(id);
            for (WatchlistItem it : current) {
                int pos = req.symbols().indexOf(it.getSymbol());
                if (pos >= 0) it.setSortOrder(pos);
            }
        }
        return all(userId);
    }

    @Transactional
    public List<WatchlistDto> delete(Long userId, Long id) {
        Watchlist w = own(userId, id);
        items.deleteAllFor(w.getId());
        lists.delete(w);
        return all(userId);
    }

    @Transactional
    public List<WatchlistDto> addItem(Long userId, Long id, String symbol) {
        Watchlist w = own(userId, id);
        String s = symbol.trim().toUpperCase();
        if (items.existsById(new WatchlistItem.Key(w.getId(), s))) return all(userId);
        if (items.countByWatchlistId(w.getId()) >= MAX_ITEMS) {
            throw ApiException.unprocessable("WATCHLIST_LIMIT_REACHED", "A watchlist can hold up to 50 stocks");
        }
        if (!market.quotes(List.of(s)).containsKey(s)) {
            throw ApiException.unprocessable("SYMBOL_NOT_LISTED", s + " is not a listed stock");
        }
        addItemRow(w.getId(), s, (int) items.countByWatchlistId(w.getId()));
        return all(userId);
    }

    @Transactional
    public List<WatchlistDto> removeItem(Long userId, Long id, String symbol) {
        Watchlist w = own(userId, id);
        items.deleteById(new WatchlistItem.Key(w.getId(), symbol.toUpperCase()));
        return all(userId);
    }

    private Watchlist own(Long userId, Long id) {
        return lists.findById(id).filter(w -> w.getUserId().equals(userId))
                .orElseThrow(() -> ApiException.notFound("WATCHLIST_NOT_FOUND", "Watchlist not found"));
    }

    private Watchlist newList(Long userId, String name, int order) {
        Watchlist w = new Watchlist();
        w.setUserId(userId);
        w.setName(name);
        w.setSortOrder(order);
        w.setCreatedAt(Instant.now());
        return lists.save(w);
    }

    private void addItemRow(Long watchlistId, String symbol, int order) {
        WatchlistItem it = new WatchlistItem();
        it.setWatchlistId(watchlistId);
        it.setSymbol(symbol);
        it.setSortOrder(order);
        it.setAddedAt(Instant.now());
        items.save(it);
    }

    private static WatchItem item(String symbol, MarketClient.Quote q) {
        if (q == null) return new WatchItem(symbol, symbol, null, null, null);
        BigDecimal change = q.ltp().subtract(q.prevClose());
        BigDecimal pct = q.prevClose().signum() == 0 ? BigDecimal.ZERO
                : change.multiply(BigDecimal.valueOf(100)).divide(q.prevClose(), 2, RoundingMode.HALF_UP);
        return new WatchItem(symbol, q.name(), q.ltp(), change, pct);
    }
}
