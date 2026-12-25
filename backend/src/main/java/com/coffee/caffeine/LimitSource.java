package com.coffee.caffeine;

/** Where the daily caffeine limit comes from (API contract section 1.3). */
public enum LimitSource {
    ADULT_DEFAULT,
    PREGNANT_OR_HIGH_SENSITIVITY,
    UNDER_18,
    PERSONAL
}
