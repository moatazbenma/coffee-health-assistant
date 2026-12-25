package com.coffee.caffeine;

import com.coffee.caffeine.CaffeineDtos.CaffeineSummary;
import com.coffee.caffeine.CaffeineDtos.DailyLimit;
import com.coffee.caffeine.CaffeineDtos.DayTotal;
import com.coffee.payment.PaymentStatus;
import com.coffee.profile.CaffeineSensitivity;
import com.coffee.profile.Profile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Caffeine per day (API contract section 8). Counts only items of orders whose payment is PAID, dated by
 * the payment's paidAt in the configured time zone (Asia/Jakarta). Computed on every request from the
 * saved order items. Uses the shared {@link Clock}, so tests can move "today". Never logs profile values.
 */
@Service
public class CaffeineService {

    private final CaffeineRepository repository;
    private final Clock clock;
    private final int adultLimitMg;
    private final int pregnantOrHighLimitMg;
    private final int under18LimitMg;
    private final ZoneId zone;

    public CaffeineService(CaffeineRepository repository, Clock clock,
                           @Value("${app.caffeine.adult-limit-mg}") int adultLimitMg,
                           @Value("${app.caffeine.pregnant-or-high-limit-mg}") int pregnantOrHighLimitMg,
                           @Value("${app.caffeine.under-18-limit-mg}") int under18LimitMg,
                           @Value("${app.caffeine.timezone}") String timezone) {
        this.repository = repository;
        this.clock = clock;
        this.adultLimitMg = adultLimitMg;
        this.pregnantOrHighLimitMg = pregnantOrHighLimitMg;
        this.under18LimitMg = under18LimitMg;
        this.zone = ZoneId.of(timezone);
    }

    /**
     * The minimum of all default limits that apply (age null = adult). A personal limit is used when it is
     * lower; only then is the source PERSONAL.
     */
    public DailyLimit dailyLimit(Profile profile) {
        int limit = adultLimitMg;
        LimitSource source = LimitSource.ADULT_DEFAULT;
        if ((profile.isPregnant() || profile.getCaffeineSensitivity() == CaffeineSensitivity.HIGH)
                && pregnantOrHighLimitMg < limit) {
            limit = pregnantOrHighLimitMg;
            source = LimitSource.PREGNANT_OR_HIGH_SENSITIVITY;
        }
        if (profile.getAge() != null && profile.getAge() < 18 && under18LimitMg < limit) {
            limit = under18LimitMg;
            source = LimitSource.UNDER_18;
        }
        Integer personal = profile.getDailyCaffeineLimitMg();
        if (personal != null && personal < limit) {
            limit = personal;
            source = LimitSource.PERSONAL;
        }
        return new DailyLimit(limit, source);
    }

    /** Caffeine (mg) of today's PAID orders, today = the current date in Asia/Jakarta. */
    @Transactional(readOnly = true)
    public int todayMg(long userId) {
        LocalDate today = today();
        return totalsPerDay(userId, today).getOrDefault(today, 0);
    }

    @Transactional(readOnly = true)
    public CaffeineSummary summary(long userId, Profile profile) {
        LocalDate today = today();
        LocalDate first = today.minusDays(6);
        Map<LocalDate, Integer> perDay = totalsPerDay(userId, first);

        List<DayTotal> last7Days = new ArrayList<>();
        for (LocalDate day = first; !day.isAfter(today); day = day.plusDays(1)) {
            last7Days.add(new DayTotal(day, perDay.getOrDefault(day, 0)));
        }

        int todayMg = perDay.getOrDefault(today, 0);
        DailyLimit limit = dailyLimit(profile);
        int percent = percentOfLimit(todayMg, limit.mg());
        return new CaffeineSummary(zone.getId(), today, todayMg, limit.mg(), limit.source(),
                Math.max(0, limit.mg() - todayMg), percent, WarningLevel.forPercent(percent),
                last7Days, CaffeineDtos.DISCLAIMER);
    }

    /** floor(todayMg * 100 / limit), so 399 of 400 is 99; with a limit of 0 the limit counts as reached (100). */
    static int percentOfLimit(int todayMg, int limitMg) {
        if (limitMg <= 0) {
            return 100;
        }
        return (int) (todayMg * 100L / limitMg);
    }

    private LocalDate today() {
        return Instant.now(clock).atZone(zone).toLocalDate();
    }

    /** Sum of quantity x caffeine per Jakarta date, for payments made on or after the start of firstDay. */
    private Map<LocalDate, Integer> totalsPerDay(long userId, LocalDate firstDay) {
        Instant since = firstDay.atStartOfDay(zone).toInstant();
        Map<LocalDate, Integer> perDay = new HashMap<>();
        for (PaidCaffeineRow row : repository.findItemsPaidSince(userId, PaymentStatus.PAID, since)) {
            perDay.merge(row.paidAt().atZone(zone).toLocalDate(), row.totalMg(), Integer::sum);
        }
        return perDay;
    }
}
