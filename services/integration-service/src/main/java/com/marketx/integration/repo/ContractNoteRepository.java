package com.marketx.integration.repo;

import com.marketx.integration.domain.ContractNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ContractNoteRepository extends JpaRepository<ContractNote, Long> {
    Optional<ContractNote> findByUserIdAndTradeDate(Long userId, LocalDate tradeDate);
    List<ContractNote> findByUserIdOrderByTradeDateDesc(Long userId);
}
