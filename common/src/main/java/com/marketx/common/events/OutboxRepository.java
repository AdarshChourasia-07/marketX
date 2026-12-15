package com.marketx.common.events;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;

public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    List<OutboxEvent> findTop100ByStatusOrderByIdAsc(String status);

    @Modifying
    @Query("delete from OutboxEvent o where o.status = 'SENT' and o.createdAt < :before")
    int deleteSentBefore(Instant before);
}
