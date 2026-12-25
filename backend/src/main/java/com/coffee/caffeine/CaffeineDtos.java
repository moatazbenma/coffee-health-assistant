package com.coffee.caffeine;

import java.time.LocalDate;
import java.util.List;

/** Response bodies of GET /api/caffeine (API contract section 8). */
public final class CaffeineDtos {

    public static final String DISCLAIMER = "General information only, not medical advice.";

    private CaffeineDtos() {
    }

    /** The daily limit that applies to one customer and the rule it comes from. */
    public record DailyLimit(int mg, LimitSource source) {
    }

    public record DayTotal(LocalDate date, int totalMg) {
    }

    public record CaffeineSummary(
            String timezone,
            LocalDate today,
            int todayMg,
            int dailyLimitMg,
            LimitSource limitSource,
            int remainingMg,
            int percentOfLimit,
            WarningLevel warningLevel,
            List<DayTotal> last7Days,
            String disclaimer) {
    }
}
