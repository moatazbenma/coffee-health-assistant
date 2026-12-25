package com.coffee.analytics;

/** One row of an analytics query. */
public record ProductTotalRow(Long productId, long quantity, long revenueIdr) {
}
