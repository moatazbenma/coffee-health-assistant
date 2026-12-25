package com.coffee.payment;

/** Status of the payment. Separate from the order status (OrderStatus). */
public enum PaymentStatus {
    PENDING,
    PAID,
    FAILED,
    EXPIRED
}
