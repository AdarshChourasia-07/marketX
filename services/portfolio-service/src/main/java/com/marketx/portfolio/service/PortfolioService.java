package com.marketx.portfolio.service;

import com.marketx.common.error.ApiException;
import com.marketx.common.util.Ist;
import com.marketx.common.util.Money;
import com.marketx.common.web.PageResponse;
import com.marketx.portfolio.client.MarketClient;
import com.marketx.portfolio.domain.*;
import com.marketx.portfolio.repo.*;
import com.marketx.portfolio.web.Dtos.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.*;

/**
 * Holdings change only through events (order.executed, ipo.listed) and share locks for SELL orders.
 * Average price follows BR-03; realized P&L follows BR-08.
 */
@Service
public class PortfolioService {

    private final HoldingRepository holdings;
    private final ShareLockRepository locks;
    private final HoldingTransactionRepository txns;
    private final RealizedTradeRepository realized;
    private final MarketClient market;

    public PortfolioService(HoldingRepository holdings, ShareLockRepository locks, HoldingTransactionRepository txns,
                            RealizedTradeRepository realized, MarketClient market) {
        this.holdings = holdings;
        this.locks = locks;
        this.txns = txns;
        this.realized = realized;
        this.market = market;
    }

    // ------------------------------------------------------------------ share locks (Order service)

    @Transactional
    public void lock(Long userId, String symbol, int quantity, String reference) {
        ShareLock existing = locks.findByReference(reference).orElse(null);
        if (existing != null && "ACTIVE".equals(existing.getStatus())) return;
        Holding h = holdings.lock(userId, symbol.toUpperCase())
                .orElseThrow(() -> ApiException.unprocessable("INSUFFICIENT_HOLDINGS", "You do not hold " + symbol));
        if (h.freeQuantity() < quantity) {
            throw ApiException.unprocessable("INSUFFICIENT_HOLDINGS", "Only " + h.freeQuantity() + " shares are free to sell");
        }
        h.setLockedQuantity(h.getLockedQuantity() + quantity);
        h.setUpdatedAt(Instant.now());
        ShareLock lock = existing != null ? existing : new ShareLock();
        lock.setHoldingId(h.getId());
        lock.setReference(reference);
        lock.setQuantity(quantity);
        lock.setStatus("ACTIVE");
        if (lock.getCreatedAt() == null) lock.setCreatedAt(Instant.now());
        lock.setUpdatedAt(Instant.now());
        locks.save(lock);
    }

    @Transactional
    public void releaseLock(String reference) {
        ShareLock lock = locks.findByReference(reference)
                .orElseThrow(() -> ApiException.notFound("LOCK_NOT_FOUND", "No shares are locked for " + reference));
        if (!"ACTIVE".equals(lock.getStatus())) return;
        Holding h = holdings.lockById(lock.getHoldingId()).orElseThrow();
        h.setLockedQuantity(Math.max(0, h.getLockedQuantity() - lock.getQuantity()));
        h.setUpdatedAt(Instant.now());
        lock.setStatus("RELEASED");
        lock.setUpdatedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public HoldingView view(Long userId, String symbol) {
        return holdings.findByUserIdAndSymbol(userId, symbol.toUpperCase())
                .map(h -> new HoldingView(h.getSymbol(), h.getQuantity(), h.getLockedQuantity(), h.freeQuantity(),
                        h.getAvgPrice().setScale(2, RoundingMode.HALF_UP)))
                .orElse(new HoldingView(symbol.toUpperCase(), 0, 0, 0, BigDecimal.ZERO));
    }

    // ------------------------------------------------------------------ applying events

    /** BUY: add shares and re-average. SELL: consume the lock, reduce shares, book realized P&L. */
    @Transactional
    public void applyExecution(long orderId, long userId, String symbol, String side, int qty,
                               BigDecimal fillPrice, BigDecimal charges, Instant at) {
        String ref = "ORDER:" + orderId;
        if (txns.existsBySourceRefAndTxnType(ref, side)) return;
        if ("BUY".equals(side)) {
            addShares(userId, symbol, qty, fillPrice);
        } else {
            Holding h = holdings.lock(userId, symbol).orElse(null);
            if (h == null) return;
            ShareLock lock = locks.findByReference(ref).orElse(null);
            int lockedToRemove = 0;
            if (lock != null && "ACTIVE".equals(lock.getStatus())) {
                lockedToRemove = lock.getQuantity();
                lock.setStatus("CONSUMED");
                lock.setUpdatedAt(Instant.now());
            }
            BigDecimal avg = h.getAvgPrice();
            h.setQuantity(Math.max(0, h.getQuantity() - qty));
            h.setLockedQuantity(Math.max(0, h.getLockedQuantity() - lockedToRemove));
            h.setInvestedAmount(Money.round(avg.multiply(BigDecimal.valueOf(h.getQuantity()))));
            if (h.getQuantity() == 0) h.setAvgPrice(BigDecimal.ZERO);
            h.setUpdatedAt(Instant.now());

            RealizedTrade r = new RealizedTrade();
            r.setUserId(userId);
            r.setSymbol(symbol);
            r.setOrderId(orderId);
            r.setQuantity(qty);
            r.setAvgBuyPrice(avg);
            r.setSellPrice(fillPrice);
            r.setCharges(charges);
            r.setRealizedPnl(Money.round(fillPrice.subtract(avg).multiply(BigDecimal.valueOf(qty)).subtract(charges)));
            r.setFinancialYear(Ist.financialYear(Ist.today()));
            r.setSoldAt(at);
            realized.save(r);
        }
        record(userId, symbol, side, qty, fillPrice, ref);
    }

    /** Allotted IPO shares arrive on listing day at the issue price. */
    @Transactional
    public void applyIpoAllotment(long ipoId, long userId, String symbol, int shares, BigDecimal issuePrice) {
        String ref = "IPO:" + ipoId + ":" + userId;
        if (shares <= 0 || txns.existsBySourceRefAndTxnType(ref, "IPO_ALLOT")) return;
        addShares(userId, symbol, shares, issuePrice);
        record(userId, symbol, "IPO_ALLOT", shares, issuePrice, ref);
    }

    /** Starter holdings for demo investors. */
    @Transactional
    public void transferIn(long userId, String symbol, int shares, BigDecimal price) {
        String ref = "DEMO:" + userId + ":" + symbol;
        if (txns.existsBySourceRefAndTxnType(ref, "TRANSFER_IN")) return;
        addShares(userId, symbol, shares, price);
        record(userId, symbol, "TRANSFER_IN", shares, price, ref);
    }

    private void addShares(long userId, String symbol, int qty, BigDecimal price) {
        Holding h = holdings.lock(userId, symbol).orElseGet(() -> {
            Holding n = new Holding();
            n.setUserId(userId);
            n.setSymbol(symbol);
            n.setCreatedAt(Instant.now());
            return n;
        });
        BigDecimal oldValue = h.getAvgPrice().multiply(BigDecimal.valueOf(h.getQuantity()));
        BigDecimal addValue = price.multiply(BigDecimal.valueOf(qty));
        int newQty = h.getQuantity() + qty;
        h.setAvgPrice(oldValue.add(addValue).divide(BigDecimal.valueOf(newQty), 4, RoundingMode.HALF_EVEN));
        h.setQuantity(newQty);
        h.setInvestedAmount(Money.round(h.getAvgPrice().multiply(BigDecimal.valueOf(newQty))));
        h.setUpdatedAt(Instant.now());
        holdings.save(h);
    }

    private void record(long userId, String symbol, String type, int qty, BigDecimal price, String ref) {
        HoldingTransaction t = new HoldingTransaction();
        t.setUserId(userId);
        t.setSymbol(symbol);
        t.setTxnType(type);
        t.setQuantity(qty);
        t.setPrice(price);
        t.setSourceRef(ref);
        t.setCreatedAt(Instant.now());
        txns.save(t);
    }

    // ------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public HoldingsResponse holdings(Long userId) {
        List<Holding> list = holdings.findByUserIdAndQuantityGreaterThanOrderBySymbol(userId, 0);
        Map<String, MarketClient.Quote> quotes = market.quotes(list.stream().map(Holding::getSymbol).toList());
        return new HoldingsResponse(Instant.now(), list.stream().map(h -> toDto(h, quotes.get(h.getSymbol()))).toList());
    }

    @Transactional(readOnly = true)
    public HoldingDetail holding(Long userId, String symbol) {
        String s = symbol.toUpperCase();
        Holding h = holdings.findByUserIdAndSymbol(userId, s)
                .orElseThrow(() -> ApiException.notFound("HOLDING_NOT_FOUND", "You do not hold " + s));
        Map<String, MarketClient.Quote> quotes = market.quotes(List.of(s));
        List<TransactionDto> history = txns.findByUserIdAndSymbolOrderByIdDesc(userId, s).stream()
                .map(t -> new TransactionDto(t.getTxnType(), t.getQuantity(), t.getPrice(), t.getSourceRef(), t.getCreatedAt()))
                .toList();
        return new HoldingDetail(toDto(h, quotes.get(s)), history);
    }

    @Transactional(readOnly = true)
    public Summary summary(Long userId) {
        List<HoldingDto> list = holdings(userId).holdings();
        BigDecimal invested = BigDecimal.ZERO, current = BigDecimal.ZERO, day = BigDecimal.ZERO;
        for (HoldingDto h : list) {
            invested = invested.add(h.invested());
            current = current.add(h.currentValue());
            day = day.add(h.dayPnl());
        }
        BigDecimal pnl = current.subtract(invested);
        BigDecimal pct = invested.signum() == 0 ? BigDecimal.ZERO
                : pnl.multiply(BigDecimal.valueOf(100)).divide(invested, 2, RoundingMode.HALF_UP);
        String fy = Ist.financialYear(Ist.today());
        return new Summary(Money.round(invested), Money.round(current), Money.round(pnl), pct, Money.round(day),
                realized.totalFor(userId, fy), fy, list.size());
    }

    @Transactional(readOnly = true)
    public PageResponse<RealizedDto> realized(Long userId, String fy, int page, int size) {
        String year = fy == null || fy.isBlank() ? Ist.financialYear(Ist.today()) : fy;
        return PageResponse.of(realized.findByUserIdAndFinancialYear(userId, year,
                        PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "soldAt"))),
                r -> new RealizedDto(r.getOrderId(), r.getSymbol(), r.getQuantity(), r.getAvgBuyPrice().setScale(2, RoundingMode.HALF_UP),
                        r.getSellPrice(), r.getCharges(), r.getRealizedPnl(), r.getSoldAt()));
    }

    @Transactional(readOnly = true)
    public List<AllocationDto> allocation(Long userId) {
        List<HoldingDto> list = holdings(userId).holdings();
        Map<String, BigDecimal> bySector = new TreeMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (HoldingDto h : list) {
            bySector.merge(h.sector() == null ? "OTHER" : h.sector(), h.currentValue(), BigDecimal::add);
            total = total.add(h.currentValue());
        }
        BigDecimal t = total;
        return bySector.entrySet().stream()
                .map(e -> new AllocationDto(e.getKey(), Money.round(e.getValue()),
                        t.signum() == 0 ? BigDecimal.ZERO : e.getValue().multiply(BigDecimal.valueOf(100)).divide(t, 2, RoundingMode.HALF_UP)))
                .sorted(Comparator.comparing(AllocationDto::value).reversed()).toList();
    }

    private HoldingDto toDto(Holding h, MarketClient.Quote q) {
        BigDecimal avg = h.getAvgPrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal ltp = q != null ? q.ltp() : avg;
        BigDecimal prev = q != null ? q.prevClose() : avg;
        BigDecimal qty = BigDecimal.valueOf(h.getQuantity());
        BigDecimal invested = h.getInvestedAmount();
        BigDecimal current = Money.round(ltp.multiply(qty));
        BigDecimal pnl = current.subtract(invested);
        BigDecimal pct = invested.signum() == 0 ? BigDecimal.ZERO
                : pnl.multiply(BigDecimal.valueOf(100)).divide(invested, 2, RoundingMode.HALF_UP);
        BigDecimal day = Money.round(ltp.subtract(prev).multiply(qty));
        return new HoldingDto(h.getSymbol(), q != null ? q.name() : h.getSymbol(), q != null ? q.sector() : null,
                h.getQuantity(), h.getLockedQuantity(), avg, ltp, prev, invested, current, pnl, pct, day);
    }
}
