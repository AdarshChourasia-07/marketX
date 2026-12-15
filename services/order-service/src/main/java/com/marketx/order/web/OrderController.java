package com.marketx.order.web;

import com.marketx.common.web.AuthUser;
import com.marketx.common.web.CurrentUser;
import com.marketx.common.web.PageResponse;
import com.marketx.common.web.UserHeaders;
import com.marketx.order.service.OrderService;
import com.marketx.order.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
public class OrderController {

    private final OrderService orders;

    public OrderController(OrderService orders) {
        this.orders = orders;
    }

    @PostMapping("/api/v1/orders/preview")
    public Preview preview(@CurrentUser AuthUser user, @Valid @RequestBody OrderRequest request) {
        return orders.preview(user, request);
    }

    /** Returns 201 with the order in its final state. A rejected or failed order is still a recorded order. */
    @PostMapping("/api/v1/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderDto place(@CurrentUser AuthUser user, @Valid @RequestBody OrderRequest request,
                          @RequestHeader(value = UserHeaders.IDEMPOTENCY_KEY, required = false) String key) {
        return orders.place(user, request, key);
    }

    @GetMapping("/api/v1/orders")
    public PageResponse<OrderDto> list(@CurrentUser AuthUser user,
                                       @RequestParam(required = false) String status,
                                       @RequestParam(required = false) String symbol,
                                       @RequestParam(required = false) String side,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return orders.list(user.id(), status, symbol, side, from, to, page, size);
    }

    @GetMapping("/api/v1/orders/{id}")
    public OrderDetail detail(@CurrentUser AuthUser user, @PathVariable Long id) {
        return orders.detail(user, id);
    }

    @PostMapping("/api/v1/orders/{id}/cancel")
    public OrderDto cancel(@CurrentUser AuthUser user, @PathVariable Long id) {
        return orders.cancel(user, id);
    }

    // ---------------------------------------------------------------- admin

    @GetMapping("/api/v1/admin/orders")
    public PageResponse<OrderDto> all(@CurrentUser AuthUser admin,
                                      @RequestParam(required = false) Long userId,
                                      @RequestParam(required = false) String status,
                                      @RequestParam(required = false) String symbol,
                                      @RequestParam(defaultValue = "0") int page,
                                      @RequestParam(defaultValue = "20") int size) {
        admin.requireAdmin();
        return orders.list(userId, status, symbol, null, null, null, page, size);
    }

    @GetMapping("/api/v1/admin/orders/stats")
    public OrderStats stats(@CurrentUser AuthUser admin,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        admin.requireAdmin();
        return orders.stats(date);
    }

    // ---------------------------------------------------------------- internal (Integration service)

    @GetMapping("/internal/executions")
    public List<OrderDto> executions(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return orders.executions(date);
    }
}
