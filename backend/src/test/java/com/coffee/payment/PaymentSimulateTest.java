package com.coffee.payment;

import com.coffee.TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import static com.coffee.TestSupport.realCsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The real path: simulate -> MockQrisProvider signs the event and POSTs it over HTTP to the running
 * server's webhook -> the payment changes. The webhook URL points at the random test port.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "app.payment.webhook-url=http://localhost:${local.server.port}/api/payments/webhook")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentSimulateTest extends TestSupport {

    private JsonNode newPayment(MockHttpSession customer) throws Exception {
        return placeOrder(customer, "{\"items\":[{\"productId\":4,\"quantity\":1}]}").get("payment");
    }

    private org.springframework.test.web.servlet.ResultActions simulate(MockHttpSession customer, long paymentId,
                                                                       String outcome) throws Exception {
        return mvc.perform(post("/api/payments/" + paymentId + "/simulate").session(customer).with(realCsrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"outcome\":\"%s\"}".formatted(outcome)));
    }

    @Test
    void simulatePaidAndFailedGoThroughTheSignedWebhook() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("sim"));

        long paid = newPayment(customer).get("id").asLong();
        simulate(customer, paid, "PAID")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.paidAt").isNotEmpty());
        mvc.perform(get("/api/payments/" + paid).session(customer))
                .andExpect(jsonPath("$.status").value("PAID"));

        long failed = newPayment(customer).get("id").asLong();
        simulate(customer, failed, "FAILED")
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.paidAt").isEmpty());

        // a payment that is no longer PENDING cannot be simulated again
        simulate(customer, paid, "FAILED")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        simulate(customer, failed, "PAID")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        mvc.perform(get("/api/payments/" + paid).session(customer)).andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void simulateValidatesTheOutcome() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("simval"));
        long id = newPayment(customer).get("id").asLong();
        simulate(customer, id, "PAID_BY_BROWSER")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        mvc.perform(get("/api/payments/" + id).session(customer)).andExpect(jsonPath("$.status").value("PENDING"));
    }
}
