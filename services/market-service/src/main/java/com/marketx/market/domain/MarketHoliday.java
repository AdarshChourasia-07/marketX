package com.marketx.market.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Entity
@Table(name = "market_holidays")
@Getter
@Setter
@NoArgsConstructor
public class MarketHoliday {
    @Id
    @Column(name = "holiday_date")
    private LocalDate date;

    @Column(nullable = false, length = 100)
    private String name;
}
