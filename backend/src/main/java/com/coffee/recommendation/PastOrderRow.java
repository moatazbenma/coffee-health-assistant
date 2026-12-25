package com.coffee.recommendation;

/** One order item of a PAID order: product id and quantity. */
public record PastOrderRow(Long productId, int quantity) {
}
