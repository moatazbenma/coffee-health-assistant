package com.coffee.payment;

import com.coffee.common.ApiException;
import com.coffee.order.Order;
import com.coffee.order.OrderStatus;
import com.coffee.payment.PaymentDtos.PaymentDto;
import com.coffee.payment.PaymentDtos.WebhookEvent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HexFormat;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Payments of orders. Every read first applies the lazy expiry rule: a PENDING payment whose
 * expiry time has passed is saved as EXPIRED. An expired payment can never become PAID.
 */
@Service
public class PaymentService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final PaymentRepository payments;
    private final PaymentEventRepository events;
    private final PaymentProvider provider;
    private final Clock clock;
    private final Duration expiry;

    public PaymentService(PaymentRepository payments, PaymentEventRepository events, PaymentProvider provider,
                          Clock clock, @Value("${app.payment.expiry-minutes}") long expiryMinutes) {
        this.payments = payments;
        this.events = events;
        this.provider = provider;
        this.clock = clock;
        this.expiry = Duration.ofMinutes(expiryMinutes);
    }

    /** Called by checkout, inside the same transaction that saves the order. */
    @Transactional
    public Payment createPending(Order order) {
        String reference = newReference();
        Instant now = Instant.now(clock);
        return payments.save(new Payment(order, reference, order.getTotalIdr(),
                provider.createQrPayload(reference, order.getTotalIdr()), now, now.plus(expiry)));
    }

    /** "QRIS-" + 10 random uppercase hex characters, unique in the database. */
    public String newReference() {
        String reference;
        do {
            byte[] bytes = new byte[5];
            RANDOM.nextBytes(bytes);
            reference = "QRIS-" + HexFormat.of().withUpperCase().formatHex(bytes);
        } while (payments.existsByReference(reference));
        return reference;
    }

    @Transactional
    public Payment forOrder(Order order) {
        Payment payment = payments.findByOrderId(order.getId())
                .orElseThrow(() -> ApiException.notFound("Payment not found"));
        return expireIfDue(payment);
    }

    /** Payments of many orders at once, keyed by order id. */
    @Transactional
    public Map<Long, Payment> forOrders(Collection<Order> orders) {
        if (orders.isEmpty()) {
            return Map.of();
        }
        return payments.findByOrderIdIn(orders.stream().map(Order::getId).toList()).stream()
                .map(this::expireIfDue)
                .collect(Collectors.toMap(p -> p.getOrder().getId(), Function.identity()));
    }

    @Transactional
    public PaymentDto getOwn(long userId, long paymentId) {
        return PaymentDto.from(expireIfDue(loadOwn(userId, paymentId)));
    }

    /**
     * Step 1 of "simulate": checks that the payment is the customer's and still PENDING.
     * noRollbackFor: if the payment just expired, the EXPIRED status is still saved.
     */
    @Transactional(noRollbackFor = ApiException.class)
    public Payment requirePendingOwn(long userId, long paymentId) {
        Payment payment = expireIfDue(loadOwn(userId, paymentId));
        requirePending(payment);
        return payment;
    }

    /**
     * Applies a webhook event whose signature was already checked (contract section 6).
     * The payment row is locked FIRST, so two identical events that arrive at the same moment are handled
     * one after the other: the second one then sees the stored event id and answers DUPLICATE.
     * Nothing changes unless all checks pass (only a due expiry is saved, see noRollbackFor).
     *
     * @return "APPLIED" or "DUPLICATE"
     */
    @Transactional(noRollbackFor = ApiException.class)
    public String applyWebhookEvent(WebhookEvent event, PaymentStatus newStatus) {
        // unknown reference (lock the row of a known one)
        Payment payment = payments.findByReferenceForUpdate(event.reference())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "UNKNOWN_REFERENCE",
                        "Unknown payment reference"));
        // the same event was already applied: change nothing
        if (events.existsByEventId(event.eventId())) {
            return "DUPLICATE";
        }
        // the amount must be exactly the amount of the payment
        if (event.amountIdr() != payment.getAmountIdr()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "AMOUNT_MISMATCH",
                    "The amount does not match the payment");
        }
        // only a PENDING (and not expired) payment of a not cancelled order can change
        expireIfDue(payment);
        requirePending(payment);
        // store the event id (unique) and change the status; paidAt is our own server time
        Instant now = Instant.now(clock);
        events.saveAndFlush(new PaymentEvent(event.eventId(), payment.getId(), newStatus, now));
        if (newStatus == PaymentStatus.PAID) {
            payment.markPaid(now);
        } else {
            payment.markFailed();
        }
        return "APPLIED";
    }

    /** True if a webhook event with this id was already stored. */
    @Transactional(readOnly = true)
    public boolean isKnownEvent(String eventId) {
        return events.existsByEventId(eventId);
    }

    /**
     * Marks every PENDING payment past its expiry time as EXPIRED in one statement.
     * Used before counting payments per status (admin analytics).
     */
    @Transactional
    public int expireAllDue() {
        return payments.expireAllDue(PaymentStatus.EXPIRED, PaymentStatus.PENDING, Instant.now(clock));
    }

    private Payment loadOwn(long userId, long paymentId) {
        return payments.findByIdAndOrderUserId(paymentId, userId)
                .orElseThrow(() -> ApiException.notFound("Payment not found"));
    }

    private Payment expireIfDue(Payment payment) {
        if (payment.expireIfDue(Instant.now(clock))) {
            payments.save(payment);
        }
        return payment;
    }

    private static void requirePending(Payment payment) {
        if (payment.getOrder().getStatus() == OrderStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_PENDING",
                    "This order was cancelled and can no longer be paid");
        }
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "PAYMENT_NOT_PENDING",
                    "This payment is " + payment.getStatus() + " and can no longer change");
        }
    }
}
