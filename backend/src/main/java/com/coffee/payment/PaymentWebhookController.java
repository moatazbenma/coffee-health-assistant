package com.coffee.payment;

import com.coffee.common.ApiException;
import com.coffee.payment.PaymentDtos.WebhookEvent;
import com.coffee.payment.PaymentDtos.WebhookResult;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

/**
 * Server-to-server webhook of the (simulated) payment provider. Public, no session, no CSRF:
 * it is protected by the HMAC-SHA256 signature in header X-Signature.
 */
@RestController
public class PaymentWebhookController {

    private final WebhookSigner signer;
    private final PaymentService paymentService;
    private final ObjectMapper objectMapper;

    public PaymentWebhookController(WebhookSigner signer, PaymentService paymentService, ObjectMapper objectMapper) {
        this.signer = signer;
        this.paymentService = paymentService;
        this.objectMapper = objectMapper;
    }

    /** The body is read as raw bytes, so the signature is checked over exactly what was sent. */
    @PostMapping("/api/payments/webhook")
    public WebhookResult receive(@RequestBody(required = false) byte[] body,
                                 @RequestHeader(value = "X-Signature", required = false) String signature) {
        byte[] raw = body == null ? new byte[0] : body;
        // 1. signature first, before the body is even parsed
        if (!signer.verify(raw, signature)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_SIGNATURE", "Missing or wrong signature");
        }
        WebhookEvent event = parse(raw);
        PaymentStatus newStatus = switch (event.status()) {
            case "PAID" -> PaymentStatus.PAID;
            case "FAILED" -> PaymentStatus.FAILED;
            default -> throw invalid("status must be PAID or FAILED");
        };
        try {
            return new WebhookResult(paymentService.applyWebhookEvent(event, newStatus));
        } catch (DataIntegrityViolationException e) {
            // The same event arrived twice at the same moment: the unique event_id stopped the second one.
            // Any other database error is NOT a duplicate and becomes a 500.
            if (paymentService.isKnownEvent(event.eventId())) {
                return new WebhookResult("DUPLICATE");
            }
            throw e;
        }
    }

    private WebhookEvent parse(byte[] raw) {
        WebhookEvent event;
        try {
            event = objectMapper.readValue(raw, WebhookEvent.class);
        } catch (IOException e) {
            throw invalid("body is not a valid webhook event");
        }
        if (event == null || event.eventId() == null || event.eventId().isBlank() || event.eventId().length() > 64
                || event.reference() == null || event.amountIdr() == null || event.status() == null) {
            throw invalid("eventId, reference, amountIdr and status are required");
        }
        return event;
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Invalid webhook: " + message);
    }
}
