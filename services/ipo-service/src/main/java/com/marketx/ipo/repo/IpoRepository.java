package com.marketx.ipo.repo;

import com.marketx.ipo.domain.Ipo;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface IpoRepository extends JpaRepository<Ipo, Long> {
    List<Ipo> findByStatusInOrderByOpenDateDesc(List<String> statuses);
    List<Ipo> findAllByOrderByIdDesc();
    List<Ipo> findByStatusAndOpenDateLessThanEqual(String status, LocalDate date);
    List<Ipo> findByStatusAndCloseDateLessThan(String status, LocalDate date);
    List<Ipo> findByStatusAndAllotmentDateLessThanEqual(String status, LocalDate date);
    boolean existsBySymbolAndStatusNot(String symbol, String status);
}
