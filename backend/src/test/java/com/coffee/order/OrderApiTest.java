package com.coffee.order;

import com.coffee.TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static com.coffee.TestSupport.realCsrf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderApiTest extends TestSupport {

    private static final String PRODUCT_BODY = """
            {"name":"%s","description":"","category":"TEA","priceIdr":%d,"caffeineMg":%d,"sugarG":5,
             "containsLactose":false,"sweetness":3,"bitterness":3,"acidity":3,"milkiness":1,"available":true}""";

    @Test
    void totalUsesDatabasePricesEvenIfTheBrowserSendsOtherPrices() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        long a = createProduct(admin, "Price Test A", 30000, 100);
        long b = createProduct(admin, "Price Test B", 12000, 40);
        MockHttpSession customer = registerCustomer(uniqueEmail("price"));

        // fake prices and a fake total are ignored; product A appears twice and is merged (1 + 2 = 3)
        String body = """
                {"totalIdr":1,"items":[
                  {"productId":%d,"quantity":1,"price":1,"unitPriceIdr":1},
                  {"productId":%d,"quantity":1,"price":1,"unitPriceIdr":1},
                  {"productId":%d,"quantity":2,"price":1,"unitPriceIdr":1}]}""".formatted(a, b, a);
        JsonNode order = placeOrder(customer, body);

        assertThat(order.get("status").asText()).isEqualTo("CREATED");
        assertThat(order.get("totalIdr").asLong()).isEqualTo(3 * 30000 + 12000);
        assertThat(order.get("customerName").asText()).isEqualTo("Tester");
        assertThat(order.get("items")).hasSize(2);
        JsonNode first = order.get("items").get(0);
        assertThat(first.get("productId").asLong()).isEqualTo(a);
        assertThat(first.get("quantity").asInt()).isEqualTo(3);
        assertThat(first.get("unitPriceIdr").asLong()).isEqualTo(30000);
        assertThat(first.get("caffeineMg").asInt()).isEqualTo(100);
        assertThat(first.get("lineTotalIdr").asLong()).isEqualTo(90000);
        assertThat(first.get("productName").asText()).isEqualTo("Price Test A");

        JsonNode payment = order.get("payment");
        assertThat(payment.get("status").asText()).isEqualTo("PENDING");
        assertThat(payment.get("amountIdr").asLong()).isEqualTo(102000);
        assertThat(payment.get("reference").asText()).matches("QRIS-[0-9A-F]{10}");
        assertThat(payment.get("qrPayload").asText()).contains("SIMULATED").contains("NO-REAL-PAYMENT");
        assertThat(java.time.Duration.between(java.time.Instant.parse(payment.get("createdAt").asText()),
                java.time.Instant.parse(payment.get("expiresAt").asText())).toMinutes()).isEqualTo(15);

        // what is saved is the database price too
        mvc.perform(get("/api/orders/" + order.get("id").asLong()).session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIdr").value(102000))
                .andExpect(jsonPath("$.items[0].unitPriceIdr").value(30000))
                .andExpect(jsonPath("$.items[1].unitPriceIdr").value(12000));
    }

    @Test
    void unknownOrUnavailableProductIsRejected() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        long id = createProduct(admin, "Soon Gone", 20000, 10);
        mvc.perform(patch("/api/admin/products/" + id + "/availability").session(admin).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false}"))
                .andExpect(status().isOk());
        MockHttpSession customer = registerCustomer(uniqueEmail("unavail"));

        for (long productId : new long[]{id, 999_999}) {
            mvc.perform(post("/api/orders").session(customer).with(realCsrf())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"items\":[{\"productId\":1,\"quantity\":1},{\"productId\":%d,\"quantity\":1}]}"
                                    .formatted(productId)))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("PRODUCT_UNAVAILABLE"));
        }
        // nothing was saved
        mvc.perform(get("/api/orders").session(customer)).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void checkoutBodyIsValidated() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("valid"));
        for (String body : new String[]{"{\"items\":[]}", "{\"items\":[{\"productId\":1,\"quantity\":0}]}",
                "{\"items\":[{\"productId\":1,\"quantity\":21}]}", "{\"items\":[{\"quantity\":1}]}"}) {
            mvc.perform(post("/api/orders").session(customer).with(realCsrf())
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        }
    }

    @Test
    void mergedQuantityAbove20IsRejected() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("merge"));
        mvc.perform(post("/api/orders").session(customer).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":1,\"quantity\":11},{\"productId\":1,\"quantity\":10}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.items").isNotEmpty());
        mvc.perform(get("/api/orders").session(customer)).andExpect(jsonPath("$.length()").value(0));

        // exactly 20 after merging is fine
        JsonNode order = placeOrder(customer,
                "{\"items\":[{\"productId\":1,\"quantity\":10},{\"productId\":1,\"quantity\":10}]}");
        assertThat(order.get("items").size()).isEqualTo(1);
        assertThat(order.get("items").get(0).get("quantity").asInt()).isEqualTo(20);
    }

    @Test
    void cancellingAnUnpaidOrderFailsItsPaymentSoItCanNeverBePaid() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        MockHttpSession customer = registerCustomer(uniqueEmail("cancel"));
        JsonNode order = placeOrder(customer, "{\"items\":[{\"productId\":2,\"quantity\":1}]}");
        long paymentId = order.get("payment").get("id").asLong();

        changeStatus(admin, "/api/admin/orders/" + order.get("id").asLong() + "/status", "CANCELLED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.payment.status").value("FAILED"));
        mvc.perform(get("/api/payments/" + paymentId).session(customer))
                .andExpect(jsonPath("$.status").value("FAILED"));

        // simulate is refused
        mvc.perform(post("/api/payments/" + paymentId + "/simulate").session(customer).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"outcome\":\"PAID\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        // a correctly signed webhook is refused too
        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), order.get("payment").get("reference").asText(),
                order.get("totalIdr").asLong(), "PAID"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        mvc.perform(get("/api/payments/" + paymentId).session(customer))
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.paidAt").isEmpty());
    }

    @Test
    void editingAProductDoesNotChangeOldOrders() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        long id = createProduct(admin, "Old Price Brew", 20000, 100);
        MockHttpSession customer = registerCustomer(uniqueEmail("old"));
        long orderId = placeOrder(customer, "{\"items\":[{\"productId\":%d,\"quantity\":2}]}".formatted(id))
                .get("id").asLong();

        mvc.perform(put("/api/admin/products/" + id).session(admin).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PRODUCT_BODY.formatted("New Name Brew", 50000, 300)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.priceIdr").value(50000));

        mvc.perform(get("/api/orders/" + orderId).session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalIdr").value(40000))
                .andExpect(jsonPath("$.items[0].productName").value("Old Price Brew"))
                .andExpect(jsonPath("$.items[0].unitPriceIdr").value(20000))
                .andExpect(jsonPath("$.items[0].caffeineMg").value(100))
                .andExpect(jsonPath("$.payment.amountIdr").value(40000));
    }

    @Test
    void customerSeesOnlyOwnOrdersAndPaymentsAndNoAdminOrderEndpoints() throws Exception {
        MockHttpSession customerA = registerCustomer(uniqueEmail("a"));
        MockHttpSession customerB = registerCustomer(uniqueEmail("b"));
        JsonNode order = placeOrder(customerA, "{\"items\":[{\"productId\":1,\"quantity\":1}]}");
        long orderId = order.get("id").asLong();
        long paymentId = order.get("payment").get("id").asLong();

        mvc.perform(get("/api/orders/" + orderId).session(customerA)).andExpect(status().isOk());
        mvc.perform(get("/api/payments/" + paymentId).session(customerA)).andExpect(status().isOk());

        mvc.perform(get("/api/orders/" + orderId).session(customerB))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/payments/" + paymentId).session(customerB))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post("/api/payments/" + paymentId + "/simulate").session(customerB).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"outcome\":\"PAID\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/orders").session(customerB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem((int) orderId))));

        mvc.perform(get("/api/admin/orders").session(customerA))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(patch("/api/admin/orders/" + orderId + "/status").session(customerA).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/orders/" + orderId).session(customerA)).andExpect(jsonPath("$.status").value("CREATED"));
    }

    @Test
    void adminStatusChangesFollowTheRules() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        MockHttpSession customer = registerCustomer(uniqueEmail("kitchen"));
        JsonNode order = placeOrder(customer, "{\"items\":[{\"productId\":2,\"quantity\":2}]}");
        long orderId = order.get("id").asLong();
        String statusUrl = "/api/admin/orders/" + orderId + "/status";

        // unpaid order cannot be prepared
        changeStatus(admin, statusUrl, "PREPARING")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATUS_CHANGE"));
        // CREATED -> COMPLETED is never allowed
        changeStatus(admin, statusUrl, "COMPLETED").andExpect(status().isConflict());

        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), order.get("payment").get("reference").asText(),
                order.get("totalIdr").asLong(), "PAID"))
                .andExpect(status().isOk());

        changeStatus(admin, statusUrl, "PREPARING")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PREPARING"))
                .andExpect(jsonPath("$.payment.status").value("PAID"));
        changeStatus(admin, statusUrl, "COMPLETED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"));
        // a completed order is final
        changeStatus(admin, statusUrl, "CANCELLED").andExpect(status().isConflict());

        mvc.perform(get("/api/admin/orders").session(admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(orderId))
                .andExpect(jsonPath("$[0].customerName").value("Tester"))
                .andExpect(jsonPath("$[0].items[0].productName", startsWith("Americano")));

        // CREATED -> CANCELLED is allowed without payment
        long other = placeOrder(customer, "{\"items\":[{\"productId\":2,\"quantity\":1}]}").get("id").asLong();
        changeStatus(admin, "/api/admin/orders/" + other + "/status", "CANCELLED")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        changeStatus(admin, "/api/admin/orders/999999/status", "CANCELLED").andExpect(status().isNotFound());
    }

    private org.springframework.test.web.servlet.ResultActions changeStatus(MockHttpSession admin, String url,
                                                                           String status) throws Exception {
        return mvc.perform(patch(url).session(admin).with(realCsrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"%s\"}".formatted(status)));
    }
}
