package com.marketx.order.service;

import com.marketx.common.error.ApiException;
import com.marketx.common.util.Ist;
import com.marketx.common.util.Money;
import com.marketx.common.web.AuthUser;
import com.marketx.common.web.PageResponse;
import com.marketx.order.client.Clients;
import com.marketx.order.domain.Order;
import com.marketx.order.repo.OrderEventRepository;
import com.marketx.order.repo.OrderRepository;
import com.marketx.order.web.Dtos.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates the BUY / SELL saga (Architecture doc, section 6):
 * validate -> reserve (block money or lock shares) -> fill at LTP -> settle -> EXECUTED,
 * and on any failure after reserving: compensate (release) -> FAILED.
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);
    private static final BigDecimal BUY_BUFFER = new BigDecimal("1.02");
    private static final int MAX_ORDERS_PER_MINUTE = 10;

    private final OrderStore store;
    private final OrderRepository orders;
    private final OrderEventRepository events;
    private final Clients clients;
    private final Map<Long, Deque<Long>> rate = new ConcurrentHashMap<>();

    public OrderService(OrderStore store, OrderRepository orders, OrderEventRepository events, Clients clients) {
        this.store = store;
        this.orders = orders;
        this.events = events;
        this.clients = clients;
    }

    /** Thrown inside the saga to stop with a business reason code. */
    private static final class SagaStop extends RuntimeException {
        final String code;
        SagaStop(String code) { super(code); this.code = code; }
    }

    // ------------------------------------------------------------------ preview

    public Preview preview(AuthUser user, OrderRequest req) {
        String symbol = req.symbol().toUpperCase();
        Clients.Quote q = clients.quote(symbol);
        BigDecimal value = Money.round(q.ltp().multiply(BigDecimal.valueOf(req.quantity())));
        Charges charges = ChargeCalculator.calculate(req.side(), value);
        BigDecimal total = "BUY".equals(req.side()) ? value.add(charges.total()) : value.subtract(charges.total());
        BigDecimal toBlock = null;
        BigDecimal available = null;
        Integer availableQty = null;
        String reason = validationReason(q, req.side());
        if ("BUY".equals(req.side())) {
            toBlock = amountToBlock(q.ltp(), req.quantity());
            available = clients.wallet(user.id()).available();
            if (reason == null && available.compareTo(toBlock) < 0) reason = "INSUFFICIENT_BALANCE";
        } else {
            availableQty = clients.holding(user.id(), symbol).freeQuantity();
            if (reason == null && availableQty < req.quantity()) reason = "INSUFFICIENT_HOLDINGS";
        }
        if (reason == null && !"VERIFIED".equals(user.kycStatus())) reason = "KYC_REQUIRED";
        String message = "KYC_REQUIRED".equals(reason) ? "Complete KYC to start trading" : OrderMessages.text(reason);
        return new Preview(symbol, q.name(), req.side(), req.quantity(), q.ltp(), value, charges, Money.round(total),
                toBlock, available, availableQty, q.marketStatus(), reason == null, reason, message);
    }

    // ------------------------------------------------------------------ place (the saga)

    public OrderDto place(AuthUser user, OrderRequest req, String idempotencyKey) {
        user.requireInvestor();
        user.requireKycVerified();
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw ApiException.badRequest("IDEMPOTENCY_KEY_REQUIRED", "Idempotency-Key header is required");
        }
        String key = idempotencyKey.length() > 64 ? idempotencyKey.substring(0, 64) : idempotencyKey;
        var existing = orders.findByUserIdAndClientRequestId(user.id(), key);
        if (existing.isPresent()) return toDto(existing.get());
        checkRate(user.id());

        String symbol = req.symbol().toUpperCase();
        String side = req.side();
        Order order = store.createPlaced(user.id(), key, symbol, side, req.quantity());
        Long id = order.getId();
        String ref = order.reference();

        // 1. validate against the live quote
        Clients.Quote q;
        try {
            q = clients.quote(symbol);
        } catch (ApiException e) {
            String code = e.getStatus() == HttpStatus.NOT_FOUND ? "STOCK_NOT_TRADABLE" : "DOWNSTREAM_ERROR";
            return toDto(store.finishUnsuccessful(id, "REJECTED", code));
        }
        String reason = validationReason(q, side);
        if (reason != null) return toDto(store.finishUnsuccessful(id, "REJECTED", reason));

        // 2. reserve money (BUY) or shares (SELL)
        BigDecimal reserved = null;
        try {
            if ("BUY".equals(side)) {
                reserved = amountToBlock(q.ltp(), req.quantity());
                clients.block(user.id(), ref, reserved, "Blocked for buy order #" + id + " (" + symbol + ")");
            } else {
                clients.lockShares(user.id(), symbol, req.quantity(), ref);
            }
        } catch (ApiException e) {
            String code = switch (e.getCode()) {
                case "INSUFFICIENT_BALANCE" -> "INSUFFICIENT_BALANCE";
                case "INSUFFICIENT_HOLDINGS" -> "INSUFFICIENT_HOLDINGS";
                default -> "DOWNSTREAM_ERROR";
            };
            if ("DOWNSTREAM_ERROR".equals(code)) compensate(side, ref);   // in case the call half-succeeded
            return toDto(store.finishUnsuccessful(id, "DOWNSTREAM_ERROR".equals(code) ? "FAILED" : "REJECTED", code));
        } catch (RuntimeException e) {
            compensate(side, ref);
            return toDto(store.finishUnsuccessful(id, "FAILED", "DOWNSTREAM_ERROR"));
        }
        store.reserved(id, q.ltp(), reserved);

        // 3. fill at the latest price and settle
        try {
            Clients.Quote fillQuote = clients.quote(symbol);
            String again = validationReason(fillQuote, side);
            if (again != null) throw new SagaStop(again);
            BigDecimal fill = fillQuote.ltp();
            BigDecimal gross = Money.round(fill.multiply(BigDecimal.valueOf(req.quantity())));
            Charges charges = ChargeCalculator.calculate(side, gross);
            BigDecimal net;
            if ("BUY".equals(side)) {
                net = gross.add(charges.total());
                if (net.compareTo(reserved) > 0) throw new SagaStop("PRICE_MOVED_BEYOND_BUFFER");
                clients.debit(ref, net, "Bought " + req.quantity() + " " + symbol + " @ " + fill + " (order #" + id + ")");
            } else {
                net = gross.subtract(charges.total());
                clients.credit(user.id(), ref, net, "Sold " + req.quantity() + " " + symbol + " @ " + fill + " (order #" + id + ")");
            }
            return toDto(store.executed(id, fill, gross, charges, net));
        } catch (SagaStop stop) {
            compensate(side, ref);
            return toDto(store.finishUnsuccessful(id, "FAILED", stop.code));
        } catch (RuntimeException e) {
            log.error("Order {} failed during execution: {}", id, e.getMessage());
            compensate(side, ref);
            return toDto(store.finishUnsuccessful(id, "FAILED", "DOWNSTREAM_ERROR"));
        }
    }

    private String validationReason(Clients.Quote q, String side) {
        if (!"OPEN".equals(q.marketStatus())) return "MARKET_CLOSED";
        if ("HALTED".equals(q.status())) return "STOCK_HALTED";
        if (!"LISTED".equals(q.status())) return "STOCK_NOT_TRADABLE";
        if ("BUY".equals(side) && "UPPER".equals(q.atCircuit())) return "CIRCUIT_HIT";
        if ("SELL".equals(side) && "LOWER".equals(q.atCircuit())) return "CIRCUIT_HIT";
        return null;
    }

    /** qty x LTP x 1.02 (buffer for price movement) plus charges on that value. */
    private static BigDecimal amountToBlock(BigDecimal ltp, int qty) {
        BigDecimal value = Money.round(ltp.multiply(BigDecimal.valueOf(qty)).multiply(BUY_BUFFER));
        return value.add(ChargeCalculator.calculate("BUY", value).total());
    }

    /** Undo a reservation. Safe to call even if nothing was reserved. */
    private void compensate(String side, String ref) {
        try {
            if ("BUY".equals(side)) clients.release(ref);
            else clients.releaseShares(ref);
        } catch (ApiException e) {
            if (!"BLOCK_NOT_FOUND".equals(e.getCode()) && !"LOCK_NOT_FOUND".equals(e.getCode())) {
                log.error("Compensation for {} failed: {} (stuck-order job will retry)", ref, e.getMessage());
            }
        } catch (RuntimeException e) {
            log.error("Compensation for {} failed: {} (stuck-order job will retry)", ref, e.getMessage());
        }
    }

    private void checkRate(Long userId) {
        long now = System.currentTimeMillis();
        Deque<Long> q = rate.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            if (q.size() >= MAX_ORDERS_PER_MINUTE) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED", "Maximum 10 orders per minute");
            }
            q.addLast(now);
        }
    }

    // ------------------------------------------------------------------ cancel and recovery

    public OrderDto cancel(AuthUser user, Long id) {
        Order o = orders.findById(id).filter(x -> x.getUserId().equals(user.id()))
                .orElseThrow(() -> ApiException.notFound("ORDER_NOT_FOUND", "Order not found"));
        if (!("PLACED".equals(o.getStatus()) || "RESERVED".equals(o.getStatus()))) {
            throw ApiException.unprocessable("ORDER_NOT_CANCELLABLE", "Only pending orders can be cancelled");
        }
        compensate(o.getSide(), o.reference());
        return toDto(store.finishUnsuccessful(id, "CANCELLED", "CANCELLED_BY_USER"));
    }

    /** Orders stuck in PLACED/RESERVED for over a minute (e.g. a service crashed mid-saga) are rolled back. */
    @Scheduled(fixedDelay = 30_000, initialDelay = 60_000)
    public void recoverStuckOrders() {
        for (Order o : orders.findByStatusInAndUpdatedAtBefore(List.of("PLACED", "RESERVED"), Instant.now().minusSeconds(60))) {
            log.warn("Recovering stuck order {}", o.getId());
            compensate(o.getSide(), o.reference());
            store.finishUnsuccessful(o.getId(), "FAILED", "TIMEOUT");
        }
    }

    // ------------------------------------------------------------------ queries

    @Transactional(readOnly = true)
    public PageResponse<OrderDto> list(Long userId, String status, String symbol, String side,
                                       LocalDate from, LocalDate to, int page, int size) {
        return PageResponse.of(orders.search(userId, blank(status), blank(symbol) == null ? null : symbol.toUpperCase(),
                blank(side), from, to, PageRequest.of(page, Math.min(size, 100), Sort.by(Sort.Direction.DESC, "id"))), this::toDto);
    }

    @Transactional(readOnly = true)
    public OrderDetail detail(AuthUser user, Long id) {
        Order o = orders.findById(id).filter(x -> user.isAdmin() || x.getUserId().equals(user.id()))
                .orElseThrow(() -> ApiException.notFound("ORDER_NOT_FOUND", "Order not found"));
        return new OrderDetail(toDto(o), events.findByOrderIdOrderByIdAsc(id).stream()
                .map(e -> new OrderEventDto(e.getFromStatus(), e.getToStatus(), e.getDetail(), e.getCreatedAt())).toList());
    }

    @Transactional(readOnly = true)
    public OrderStats stats(LocalDate date) {
        LocalDate d = date == null ? Ist.today() : date;
        Map<String, Long> byStatus = new LinkedHashMap<>();
        long total = 0;
        for (Object[] row : orders.countByStatus(d)) {
            byStatus.put((String) row[0], (Long) row[1]);
            total += (Long) row[1];
        }
        List<TopTraded> top = orders.topTraded(d, PageRequest.of(0, 5)).stream()
                .map(r -> new TopTraded((String) r[0], (BigDecimal) r[1], ((Number) r[2]).longValue())).toList();
        return new OrderStats(d, byStatus, total, orders.tradedValue(d), orders.activeTraders(d), top);
    }

    @Transactional(readOnly = true)
    public List<OrderDto> executions(LocalDate date) {
        return orders.findByTradeDateAndStatusOrderByUserIdAscExecutedAtAsc(date, "EXECUTED").stream().map(this::toDto).toList();
    }

    private static String blank(String s) { return s == null || s.isBlank() ? null : s; }

    OrderDto toDto(Order o) {
        Charges charges = o.getTotalCharges() == null ? null
                : new Charges(o.getBrokerage(), o.getStt(), o.getExchangeFee(), o.getGst(), o.getStampDuty(), o.getTotalCharges());
        return new OrderDto(o.getId(), o.getSymbol(), o.getSide(), o.getOrderType(), o.getQuantity(), o.getStatus(),
                o.getReasonCode(), OrderMessages.text(o.getReasonCode()), o.getQuotePrice(), o.getFillPrice(),
                o.getGrossAmount(), charges, o.getNetAmount(), o.getTradeDate(), o.getPlacedAt(), o.getExecutedAt(), o.getUserId());
    }
}
