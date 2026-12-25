package com.coffee.payment;

import com.coffee.TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The webhook checks signature, reference and amount before any change, and applies each event once. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentWebhookTest extends TestSupport {

    @Autowired
    private PaymentEventRepository paymentEvents;

    private JsonNode newPendingPayment() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("pay"));
        JsonNode order = placeOrder(customer, "{\"items\":[{\"productId\":1,\"quantity\":2}]}");
        return order.get("payment");
    }

    private String paymentStatus(long paymentId) {
        return paymentRepository.findById(paymentId).orElseThrow().getStatus().name();
    }

    @Autowired
    private PaymentRepository paymentRepository;

    @Test
    void wrongOrMissingSignatureIsRejectedAndChangesNothing() throws Exception {
        JsonNode payment = newPendingPayment();
        String body = webhookBody(UUID.randomUUID().toString(), payment.get("reference").asText(),
                payment.get("amountIdr").asLong(), "PAID");

        // signed with another secret
        mvc.perform(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Signature", new WebhookSigner("some-other-secret")
                                .sign(body.getBytes(StandardCharsets.UTF_8)))
                        .content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"));
        // no signature
        mvc.perform(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_SIGNATURE"));
        // correct signature of a different body (the amount was changed after signing)
        String signedForOther = webhookSigner.sign(body.getBytes(StandardCharsets.UTF_8));
        mvc.perform(post("/api/payments/webhook").contentType(MediaType.APPLICATION_JSON)
                        .header("X-Signature", signedForOther)
                        .content(body.replace("\"amountIdr\":" + payment.get("amountIdr").asLong(), "\"amountIdr\":1")))
                .andExpect(status().isUnauthorized());

        assertThat(paymentStatus(payment.get("id").asLong())).isEqualTo("PENDING");
    }

    @Test
    void wrongAmountAndUnknownReferenceAreRejected() throws Exception {
        JsonNode payment = newPendingPayment();
        String reference = payment.get("reference").asText();

        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), reference, 1, "PAID"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("AMOUNT_MISMATCH"));
        assertThat(paymentStatus(payment.get("id").asLong())).isEqualTo("PENDING");

        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), "QRIS-0000000000",
                payment.get("amountIdr").asLong(), "PAID"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("UNKNOWN_REFERENCE"));

        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), reference,
                payment.get("amountIdr").asLong(), "REFUNDED"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(paymentStatus(payment.get("id").asLong())).isEqualTo("PENDING");
    }

    @Test
    void duplicateWebhookChangesNothing() throws Exception {
        JsonNode payment = newPendingPayment();
        long paymentId = payment.get("id").asLong();
        String body = webhookBody(UUID.randomUUID().toString(), payment.get("reference").asText(),
                payment.get("amountIdr").asLong(), "PAID");

        sendSignedWebhook(body).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("APPLIED"));
        Payment afterFirst = paymentRepository.findById(paymentId).orElseThrow();
        assertThat(afterFirst.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(afterFirst.getPaidAt()).isNotNull();

        sendSignedWebhook(body).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("DUPLICATE"));
        Payment afterSecond = paymentRepository.findById(paymentId).orElseThrow();
        assertThat(afterSecond.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(afterSecond.getPaidAt()).isEqualTo(afterFirst.getPaidAt());
        assertThat(paymentEvents.countByPaymentId(paymentId)).isEqualTo(1);

        // a NEW event for the already paid payment is refused too
        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), payment.get("reference").asText(),
                payment.get("amountIdr").asLong(), "FAILED"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        assertThat(paymentStatus(paymentId)).isEqualTo("PAID");
        assertThat(paymentEvents.countByPaymentId(paymentId)).isEqualTo(1);
    }

    @Test
    void webhookNeedsNoSessionOrCsrfButSimulateDoes() throws Exception {
        JsonNode payment = newPendingPayment();
        // anonymous simulate is refused (401), the browser can never set a status itself
        mvc.perform(post("/api/payments/" + payment.get("id").asLong() + "/simulate")
                        .with(realCsrf()).contentType(MediaType.APPLICATION_JSON).content("{\"outcome\":\"PAID\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/payments/" + payment.get("id").asLong())).andExpect(status().isUnauthorized());
    }
}
