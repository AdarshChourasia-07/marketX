package com.marketx.wallet.repo;

import com.marketx.wallet.domain.LedgerEntry;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface LedgerRepository extends JpaRepository<LedgerEntry, Long> {

    Optional<LedgerEntry> findFirstByReferenceAndEntryType(String reference, String entryType);

    @Query("""
            select e from LedgerEntry e
            where e.walletId = :walletId
              and (:type is null or e.entryType = :type)
              and (:from is null or e.createdAt >= :from)
              and (:to is null or e.createdAt < :to)
            """)
    Page<LedgerEntry> search(Long walletId, String type, Instant from, Instant to, Pageable pageable);

    @Query("""
            select e from LedgerEntry e
            where e.walletId = :walletId and e.createdAt >= :from and e.createdAt < :to
            order by e.id desc
            """)
    List<LedgerEntry> range(Long walletId, Instant from, Instant to);

    @Query("select coalesce(sum(e.amount), 0) from LedgerEntry e where e.walletId = :walletId and e.entryType = 'ADD' and e.createdAt >= :since")
    BigDecimal sumAddedSince(Long walletId, Instant since);
}
