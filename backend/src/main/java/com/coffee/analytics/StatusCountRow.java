package com.coffee.analytics;

import com.coffee.payment.PaymentStatus;

/** One row of an analytics query. */
public record StatusCountRow(PaymentStatus status, long count) {
}
