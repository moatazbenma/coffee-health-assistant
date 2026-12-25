package com.coffee.caffeine;

/** Caffeine warning shown to the customer: at 80 % and at 100 % of the daily limit. */
public enum WarningLevel {
    NONE,
    WARNING_80,
    LIMIT_100;

    public static WarningLevel forPercent(int percentOfLimit) {
        if (percentOfLimit >= 100) {
            return LIMIT_100;
        }
        if (percentOfLimit >= 80) {
            return WARNING_80;
        }
        return NONE;
    }
}
