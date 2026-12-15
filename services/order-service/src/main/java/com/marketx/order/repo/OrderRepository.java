package com.marketx.order.repo;

import com.marketx.order.domain.Order;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByUserIdAndClientRequestId(Long userId, String clientRequestId);

    @Query("""
            select o from Order o
            where (:userId is null or o.userId = :userId)
              and (:status is null or o.status = :status)
              and (:symbol is null or o.symbol = :symbol)
              and (:side is null or o.side = :side)
              and (:from is null or o.tradeDate >= :from)
              and (:to is null or o.tradeDate <= :to)
            """)
    Page<Order> search(Long userId, String status, String symbol, String side, LocalDate from, LocalDate to, Pageable pageable);

    List<Order> findByStatusInAndUpdatedAtBefore(List<String> statuses, Instant before);

    List<Order> findByTradeDateAndStatusOrderByUserIdAscExecutedAtAsc(LocalDate tradeDate, String status);

    @Query("select o.status, count(o) from Order o where o.tradeDate = :date group by o.status")
    List<Object[]> countByStatus(LocalDate date);

    @Query("select coalesce(sum(o.grossAmount), 0) from Order o where o.tradeDate = :date and o.status = 'EXECUTED'")
    BigDecimal tradedValue(LocalDate date);

    @Query("select count(distinct o.userId) from Order o where o.tradeDate = :date and o.status = 'EXECUTED'")
    long activeTraders(LocalDate date);

    @Query("""
            select o.symbol, sum(o.grossAmount), sum(o.quantity) from Order o
            where o.tradeDate = :date and o.status = 'EXECUTED'
            group by o.symbol order by sum(o.grossAmount) desc
            """)
    List<Object[]> topTraded(LocalDate date, Pageable pageable);
}
