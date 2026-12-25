package com.coffee.analytics;

import java.time.Instant;

/** One row of an analytics query. */
public record SaleRow(Instant paidAt, long amountIdr) {
}
