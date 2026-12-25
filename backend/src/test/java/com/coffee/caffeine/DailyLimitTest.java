package com.coffee.caffeine;

import com.coffee.caffeine.CaffeineDtos.DailyLimit;
import com.coffee.profile.CaffeineSensitivity;
import com.coffee.profile.Profile;
import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

/** Daily limit rules (API contract section 8), without Spring. */
class DailyLimitTest {

    private final CaffeineService service = new CaffeineService(null, Clock.systemUTC(), 400, 200, 100,
            "Asia/Jakarta");

    private static Profile profile(Integer age, CaffeineSensitivity sensitivity, boolean pregnant, Integer personal) {
        Profile p = Profile.defaults(1L);
        p.update(age, sensitivity, pregnant, false, false, personal, 3, 3, 3, 3);
        return p;
    }

    @Test
    void defaults() {
        assertThat(service.dailyLimit(profile(30, CaffeineSensitivity.MEDIUM, false, null)))
                .isEqualTo(new DailyLimit(400, LimitSource.ADULT_DEFAULT));
        assertThat(service.dailyLimit(profile(null, CaffeineSensitivity.LOW, false, null)))
                .isEqualTo(new DailyLimit(400, LimitSource.ADULT_DEFAULT));
        assertThat(service.dailyLimit(profile(30, CaffeineSensitivity.MEDIUM, true, null)))
                .isEqualTo(new DailyLimit(200, LimitSource.PREGNANT_OR_HIGH_SENSITIVITY));
        assertThat(service.dailyLimit(profile(30, CaffeineSensitivity.HIGH, false, null)))
                .isEqualTo(new DailyLimit(200, LimitSource.PREGNANT_OR_HIGH_SENSITIVITY));
        assertThat(service.dailyLimit(profile(17, CaffeineSensitivity.MEDIUM, false, null)))
                .isEqualTo(new DailyLimit(100, LimitSource.UNDER_18));
        assertThat(service.dailyLimit(profile(18, CaffeineSensitivity.MEDIUM, false, null)))
                .isEqualTo(new DailyLimit(400, LimitSource.ADULT_DEFAULT));
        // under 18 and HIGH: the lowest default wins
        assertThat(service.dailyLimit(profile(16, CaffeineSensitivity.HIGH, true, null)))
                .isEqualTo(new DailyLimit(100, LimitSource.UNDER_18));
    }

    @Test
    void lowerPersonalLimitWinsHigherIsIgnored() {
        assertThat(service.dailyLimit(profile(30, CaffeineSensitivity.MEDIUM, false, 250)))
                .isEqualTo(new DailyLimit(250, LimitSource.PERSONAL));
        assertThat(service.dailyLimit(profile(30, CaffeineSensitivity.MEDIUM, false, 600)))
                .isEqualTo(new DailyLimit(400, LimitSource.ADULT_DEFAULT));
        assertThat(service.dailyLimit(profile(30, CaffeineSensitivity.HIGH, false, 300)))
                .isEqualTo(new DailyLimit(200, LimitSource.PREGNANT_OR_HIGH_SENSITIVITY));
        // equal is not "lower": the default keeps its source
        assertThat(service.dailyLimit(profile(30, CaffeineSensitivity.HIGH, false, 200)))
                .isEqualTo(new DailyLimit(200, LimitSource.PREGNANT_OR_HIGH_SENSITIVITY));
    }

    @Test
    void percentAndWarningLevel() {
        assertThat(CaffeineService.percentOfLimit(316, 400)).isEqualTo(79);
        assertThat(WarningLevel.forPercent(79)).isEqualTo(WarningLevel.NONE);
        assertThat(WarningLevel.forPercent(80)).isEqualTo(WarningLevel.WARNING_80);
        assertThat(WarningLevel.forPercent(99)).isEqualTo(WarningLevel.WARNING_80);
        assertThat(WarningLevel.forPercent(100)).isEqualTo(WarningLevel.LIMIT_100);
        assertThat(CaffeineService.percentOfLimit(0, 0)).isEqualTo(100);
    }

    @Test
    void percentIsFloorSoAlmostAtLimitIsStillOnlyAWarning() {
        int percent = CaffeineService.percentOfLimit(399, 400);
        assertThat(percent).isEqualTo(99);
        assertThat(WarningLevel.forPercent(percent)).isEqualTo(WarningLevel.WARNING_80);
        assertThat(CaffeineService.percentOfLimit(400, 400)).isEqualTo(100);
        assertThat(WarningLevel.forPercent(CaffeineService.percentOfLimit(400, 400)))
                .isEqualTo(WarningLevel.LIMIT_100);
        assertThat(CaffeineService.percentOfLimit(319, 400)).isEqualTo(79); // 79.75 is not rounded up to 80
    }
}
