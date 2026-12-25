package com.coffee.payment;

import com.coffee.MutableClock;
import com.coffee.TestClockConfig;
import com.coffee.TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A payment expires 15 minutes after it was created and can then never become PAID. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
class PaymentExpiryTest extends TestSupport {

    @Autowired
    private MutableClock clock;

    @Test
    void pendingPaymentExpiresAfter15MinutesAndCannotBePaidAnymore() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("exp"));
        JsonNode order = placeOrder(customer, "{\"items\":[{\"productId\":1,\"quantity\":1}]}");
        JsonNode payment = order.get("payment");
        long paymentId = payment.get("id").asLong();

        clock.advance(Duration.ofMinutes(14));
        mvc.perform(get("/api/payments/" + paymentId).session(customer))
                .andExpect(jsonPath("$.status").value("PENDING"));

        clock.advance(Duration.ofMinutes(2)); // 16 minutes after creation
        mvc.perform(get("/api/payments/" + paymentId).session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("EXPIRED"));

        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), payment.get("reference").asText(),
                payment.get("amountIdr").asLong(), "PAID"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));

        mvc.perform(get("/api/orders/" + order.get("id").asLong()).session(customer))
                .andExpect(jsonPath("$.payment.status").value("EXPIRED"))
                .andExpect(jsonPath("$.payment.paidAt").isEmpty());
    }

    @Test
    void webhookItselfAppliesTheExpiryFirst() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("exp2"));
        JsonNode payment = placeOrder(customer, "{\"items\":[{\"productId\":2,\"quantity\":1}]}").get("payment");

        clock.advance(Duration.ofMinutes(16));
        // no read in between: the webhook sees the expiry itself, and the EXPIRED status is saved
        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), payment.get("reference").asText(),
                payment.get("amountIdr").asLong(), "PAID"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        mvc.perform(get("/api/payments/" + payment.get("id").asLong()).session(customer))
                .andExpect(jsonPath("$.status").value("EXPIRED"));
    }
}
