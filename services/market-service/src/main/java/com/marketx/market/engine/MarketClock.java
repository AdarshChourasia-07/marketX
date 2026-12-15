package com.marketx.market.engine;

import com.marketx.common.util.Ist;
import com.marketx.market.domain.MarketHoliday;
import com.marketx.market.repo.HolidayRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Decides whether the market is OPEN, PRE_OPEN or CLOSED.
 * ALWAYS_OPEN: open 24x7 (handy for learning at night); REAL_HOURS: NSE-like hours in IST.
 * An admin override (force open / force close) wins over both.
 */
@Component
public class MarketClock {

    public static final LocalTime PRE_OPEN = LocalTime.of(9, 0);
    public static final LocalTime OPEN = LocalTime.of(9, 15);
    public static final LocalTime CLOSE = LocalTime.of(15, 30);

    public enum Mode { ALWAYS_OPEN, REAL_HOURS }
    public enum Override { NONE, OPEN, CLOSED }

    private final HolidayRepository holidays;
    private final Mode mode;
    private volatile Override override = Override.NONE;
    private volatile Set<LocalDate> holidayCache = Set.of();
    private volatile long holidayCacheAt;

    public MarketClock(HolidayRepository holidays, @Value("${marketx.market.mode:ALWAYS_OPEN}") String mode) {
        this.holidays = holidays;
        this.mode = Mode.valueOf(mode.trim().toUpperCase());
    }

    public Mode mode() { return mode; }
    public Override override() { return override; }
    public void setOverride(Override override) { this.override = override; }

    public String status() {
        if (override == Override.OPEN) return "OPEN";
        if (override == Override.CLOSED) return "CLOSED";
        if (mode == Mode.ALWAYS_OPEN) return "OPEN";
        ZonedDateTime now = Ist.now();
        if (!isTradingDay(now.toLocalDate())) return "CLOSED";
        LocalTime t = now.toLocalTime();
        if (!t.isBefore(OPEN) && t.isBefore(CLOSE)) return "OPEN";
        if (!t.isBefore(PRE_OPEN) && t.isBefore(OPEN)) return "PRE_OPEN";
        return "CLOSED";
    }

    /** True in REAL_HOURS mode once today's 15:30 has passed (time to run end-of-day). */
    public boolean pastCloseToday() {
        return mode == Mode.REAL_HOURS && !Ist.now().toLocalTime().isBefore(CLOSE);
    }

    public boolean isTradingDay(LocalDate date) {
        DayOfWeek d = date.getDayOfWeek();
        if (d == DayOfWeek.SATURDAY || d == DayOfWeek.SUNDAY) return false;
        return !holidays().contains(date);
    }

    /** Next time the market opens (IST), or null when it is open now. */
    public ZonedDateTime nextOpen() {
        if ("OPEN".equals(status())) return null;
        if (mode == Mode.ALWAYS_OPEN) return null;
        ZonedDateTime now = Ist.now();
        LocalDate day = now.toLocalDate();
        if (now.toLocalTime().isBefore(OPEN) && isTradingDay(day)) return day.atTime(OPEN).atZone(Ist.ZONE);
        do { day = day.plusDays(1); } while (!isTradingDay(day));
        return day.atTime(OPEN).atZone(Ist.ZONE);
    }

    public void refreshHolidays() { holidayCacheAt = 0; }

    private Set<LocalDate> holidays() {
        if (System.currentTimeMillis() - holidayCacheAt > 600_000) {
            holidayCache = holidays.findAll().stream().map(MarketHoliday::getDate).collect(Collectors.toSet());
            holidayCacheAt = System.currentTimeMillis();
        }
        return holidayCache;
    }
}
