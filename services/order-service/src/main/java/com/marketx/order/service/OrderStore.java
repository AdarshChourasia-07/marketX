package com.marketx.order.service;

import com.marketx.common.events.OutboxPublisher;
import com.marketx.common.events.Topics;
import com.marketx.common.util.Ist;
import com.marketx.order.domain.Order;
import com.marketx.order.domain.OrderEvent;
import com.marketx.order.repo.OrderEventRepository;
import com.marketx.order.repo.OrderRepository;
import com.marketx.order.web.Dtos.Charges;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Each saga step commits on its own (remote calls never run inside a DB transaction).
 * Final states publish their Kafka event through the outbox in the same transaction.
 */
@Service
public class OrderStore {

    private final OrderRepository orders;
    private final OrderEventRepository events;
    private final OutboxPublisher outbox;

    public OrderStore(OrderRepository orders, OrderEventRepository events, OutboxPublisher outbox) {
        this.orders = orders;
        this.events = events;
        this.outbox = outbox;
    }

    @Transactional
    public Order createPlaced(Long userId, String clientRequestId, String symbol, String side, int quantity) {
        Order o = new Order();
        o.setUserId(userId);
        o.setClientRequestId(clientRequestId);
        o.setSymbol(symbol);
        o.setSide(side);
        o.setQuantity(quantity);
        o.setStatus("PLACED");
        o.setTradeDate(Ist.today());
        o.setPlacedAt(Instant.now());
        o.setUpdatedAt(Instant.now());
        orders.save(o);
        audit(o.getId(), null, "PLACED", side + " " + quantity + " " + symbol);
        return o;
    }

    @Transactional
    public Order reserved(Long id, BigDecimal quotePrice, BigDecimal reservedAmount) {
        Order o = orders.findById(id).orElseThrow();
        String from = o.getStatus();
        o.setStatus("RESERVED");
        o.setQuotePrice(quotePrice);
        o.setReservedAmount(reservedAmount);
        o.setUpdatedAt(Instant.now());
        audit(id, from, "RESERVED", reservedAmount == null ? "Shares locked" : "Funds blocked: " + reservedAmount);
        return o;
    }

    @Transactional
    public Order executed(Long id, BigDecimal fillPrice, BigDecimal gross, Charges charges, BigDecimal net) {
        Order o = orders.findById(id).orElseThrow();
        String from = o.getStatus();
        o.setStatus("EXECUTED");
        o.setFillPrice(fillPrice);
        o.setGrossAmount(gross);
        o.setBrokerage(charges.brokerage());
        o.setStt(charges.stt());
        o.setExchangeFee(charges.exchange());
        o.setGst(charges.gst());
        o.setStampDuty(charges.stamp());
        o.setTotalCharges(charges.total());
        o.setNetAmount(net);
        o.setExecutedAt(Instant.now());
        o.setUpdatedAt(Instant.now());
        audit(id, from, "EXECUTED", "Filled at " + fillPrice);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("orderId", o.getId());
        data.put("userId", o.getUserId());
        data.put("symbol", o.getSymbol());
        data.put("side", o.getSide());
        data.put("quantity", o.getQuantity());
        data.put("fillPrice", fillPrice);
        data.put("grossAmount", gross);
        data.put("charges", charges.total());
        data.put("netAmount", net);
        data.put("tradeDate", o.getTradeDate().toString());
        data.put("executedAt", o.getExecutedAt().toString());
        outbox.publish(Topics.ORDER_EXECUTED, o.getUserId().toString(), "order.executed", data);
        return o;
    }

    /** REJECTED (nothing was reserved), FAILED (reservation undone) or CANCELLED. */
    @Transactional
    public Order finishUnsuccessful(Long id, String status, String reasonCode) {
        Order o = orders.findById(id).orElseThrow();
        String from = o.getStatus();
        if (!("PLACED".equals(from) || "RESERVED".equals(from))) return o;
        o.setStatus(status);
        o.setReasonCode(reasonCode);
        o.setUpdatedAt(Instant.now());
        audit(id, from, status, OrderMessages.text(reasonCode));

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("orderId", o.getId());
        data.put("userId", o.getUserId());
        data.put("symbol", o.getSymbol());
        data.put("side", o.getSide());
        data.put("quantity", o.getQuantity());
        data.put("status", status);
        data.put("reasonCode", reasonCode);
        data.put("message", OrderMessages.text(reasonCode));
        outbox.publish(Topics.ORDER_FAILED, o.getUserId().toString(), "order.failed", data);
        return o;
    }

    private void audit(Long orderId, String from, String to, String detail) {
        OrderEvent e = new OrderEvent();
        e.setOrderId(orderId);
        e.setFromStatus(from);
        e.setToStatus(to);
        e.setDetail(detail == null ? null : detail.length() > 300 ? detail.substring(0, 300) : detail);
        e.setCreatedAt(Instant.now());
        events.save(e);
    }
}
