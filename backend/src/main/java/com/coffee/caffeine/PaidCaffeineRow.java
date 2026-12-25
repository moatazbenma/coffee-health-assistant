package com.coffee.caffeine;

import java.time.Instant;

/** One order item of a PAID order: when it was paid, how many units and the saved caffeine of one unit. */
public record PaidCaffeineRow(Instant paidAt, int quantity, int caffeineMg) {

    public int totalMg() {
        return quantity * caffeineMg;
    }
}
