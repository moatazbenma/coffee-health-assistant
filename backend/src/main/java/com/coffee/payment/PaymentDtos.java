package com.coffee.payment;

import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** Request and response bodies of the payment endpoints (API contract section 6). */
public final class PaymentDtos {

    private PaymentDtos() {
    }

    public record PaymentDto(Long id, Long orderId, String reference, PaymentStatus status, long amountIdr,
                             String qrPayload, Instant createdAt, Instant expiresAt, Instant paidAt) {

        public static PaymentDto from(Payment p) {
            return new PaymentDto(p.getId(), p.getOrder().getId(), p.getReference(), p.getStatus(), p.getAmountIdr(),
                    p.getQrPayload(), p.getCreatedAt(), p.getExpiresAt(), p.getPaidAt());
        }
    }

    /** The two outcomes a customer can simulate. The browser never sets a status directly. */
    public enum SimulateOutcome {
        PAID,
        FAILED
    }

    public record SimulateRequest(@NotNull SimulateOutcome outcome) {
    }

    /** JSON body of POST /api/payments/webhook. status is "PAID" or "FAILED". */
    public record WebhookEvent(String eventId, String reference, Long amountIdr, String status, Instant occurredAt) {
    }

    /** Answer of the webhook: "APPLIED" or "DUPLICATE". */
    public record WebhookResult(String result) {
    }
}
