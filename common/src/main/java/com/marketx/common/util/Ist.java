package com.marketx.common.util;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/** Indian Standard Time helpers: the market calendar runs in IST, storage is UTC. */
public final class Ist {
    public static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");

    private Ist() {}

    public static LocalDate today() { return LocalDate.now(ZONE); }
    public static ZonedDateTime now() { return ZonedDateTime.now(ZONE); }

    /** Indian financial year label, April to March, e.g. "2026-27". */
    public static String financialYear(LocalDate date) {
        int start = date.getMonthValue() >= 4 ? date.getYear() : date.getYear() - 1;
        return start + "-" + String.format("%02d", (start + 1) % 100);
    }
}
