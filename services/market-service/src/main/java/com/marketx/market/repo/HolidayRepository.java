package com.marketx.market.repo;

import com.marketx.market.domain.MarketHoliday;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface HolidayRepository extends JpaRepository<MarketHoliday, LocalDate> {
    List<MarketHoliday> findByDateGreaterThanEqualOrderByDateAsc(LocalDate from);
}
