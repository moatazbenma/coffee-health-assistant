package com.coffee.order;

import java.util.Map;
import java.util.Set;

/** Status of the order itself. The payment has its own, separate status (PaymentStatus). */
public enum OrderStatus {
    CREATED,
    PREPARING,
    COMPLETED,
    CANCELLED;

    /** The only changes an admin may make (API contract section 5). CREATED -> PREPARING also needs a PAID payment. */
    private static final Map<OrderStatus, Set<OrderStatus>> ALLOWED = Map.of(
            CREATED, Set.of(PREPARING, CANCELLED),
            PREPARING, Set.of(COMPLETED, CANCELLED),
            COMPLETED, Set.of(),
            CANCELLED, Set.of());

    public boolean canChangeTo(OrderStatus next) {
        return ALLOWED.get(this).contains(next);
    }
}
