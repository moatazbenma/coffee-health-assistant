package com.coffee.caffeine;

import com.coffee.MutableClock;
import com.coffee.TestClockConfig;
import com.coffee.TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Caffeine counts only PAID orders, dated by paidAt in Asia/Jakarta (API contract section 8). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
class CaffeineApiTest extends TestSupport {

    /** Caffe Latte: 128 mg per unit (seed data). */
    private static final String TWO_LATTES = "{\"items\":[{\"productId\":4,\"quantity\":2}]}";

    @Autowired
    private MutableClock clock;

    @BeforeEach
    void middayInJakarta() {
        clock.set(Instant.parse("2026-12-25T03:00:00Z")); // 10:00 in Jakarta
    }

    private JsonNode caffeine(MockHttpSession customer) throws Exception {
        return json(mvc.perform(get("/api/caffeine").session(customer))
                .andExpect(status().isOk())
                .andReturn());
    }

    @Test
    void onlyPaidOrdersAddCaffeine() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("caf"));

        placeOrder(customer, TWO_LATTES); // stays PENDING
        JsonNode failed = placeOrder(customer, TWO_LATTES);
        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), failed.get("payment").get("reference").asText(),
                failed.get("totalIdr").asLong(), "FAILED")).andExpect(status().isOk());
        assertThat(caffeine(customer).get("todayMg").asInt()).isZero();

        payOrder(placeOrder(customer, TWO_LATTES));
        JsonNode result = caffeine(customer);
        assertThat(result.get("todayMg").asInt()).isEqualTo(2 * 128);
        assertThat(result.get("timezone").asText()).isEqualTo("Asia/Jakarta");
        assertThat(result.get("today").asText()).isEqualTo("2026-12-25");
        assertThat(result.get("dailyLimitMg").asInt()).isEqualTo(400);
        assertThat(result.get("limitSource").asText()).isEqualTo("ADULT_DEFAULT");
        assertThat(result.get("remainingMg").asInt()).isEqualTo(400 - 256);
        assertThat(result.get("percentOfLimit").asInt()).isEqualTo(64);
        assertThat(result.get("warningLevel").asText()).isEqualTo("NONE");
        assertThat(result.get("disclaimer").asText()).isEqualTo("General information only, not medical advice.");
    }

    @Test
    void theDayChangesAtMidnightJakartaTime() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("midnight"));
        clock.set(Instant.parse("2026-12-24T16:30:00Z")); // 23:30 on 24 December in Jakarta
        payOrder(placeOrder(customer, TWO_LATTES));

        JsonNode before = caffeine(customer);
        assertThat(before.get("today").asText()).isEqualTo("2026-12-24");
        assertThat(before.get("todayMg").asInt()).isEqualTo(256);

        clock.set(Instant.parse("2026-12-24T17:00:00Z")); // 00:00 on 25 December in Jakarta (still 24th in UTC)
        JsonNode after = caffeine(customer);
        assertThat(after.get("today").asText()).isEqualTo("2026-12-25");
        assertThat(after.get("todayMg").asInt()).isZero();
        JsonNode days = after.get("last7Days");
        assertThat(days.size()).isEqualTo(7);
        assertThat(days.get(0).get("date").asText()).isEqualTo("2026-12-19");
        assertThat(days.get(6).get("date").asText()).isEqualTo("2026-12-25");
        assertThat(days.get(6).get("totalMg").asInt()).isZero();
        assertThat(days.get(5).get("date").asText()).isEqualTo("2026-12-24");
        assertThat(days.get(5).get("totalMg").asInt()).isEqualTo(256);
    }

    @Test
    void warningAt80AndLimitAt100Percent() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        long eighty = createProduct(admin, "Test 80 mg", 10000, 80);
        long thirty = createProduct(admin, "Test 30 mg", 10000, 30);
        MockHttpSession customer = registerCustomer(uniqueEmail("warn"));
        putProfile(customer, "Warn", 30, "MEDIUM", false, false, false, 100);

        payOrder(placeOrder(customer, "{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(eighty)));
        JsonNode at80 = caffeine(customer);
        assertThat(at80.get("dailyLimitMg").asInt()).isEqualTo(100);
        assertThat(at80.get("limitSource").asText()).isEqualTo("PERSONAL");
        assertThat(at80.get("percentOfLimit").asInt()).isEqualTo(80);
        assertThat(at80.get("warningLevel").asText()).isEqualTo("WARNING_80");
        assertThat(at80.get("remainingMg").asInt()).isEqualTo(20);

        payOrder(placeOrder(customer, "{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(thirty)));
        JsonNode over = caffeine(customer);
        assertThat(over.get("todayMg").asInt()).isEqualTo(110);
        assertThat(over.get("percentOfLimit").asInt()).isEqualTo(110);
        assertThat(over.get("warningLevel").asText()).isEqualTo("LIMIT_100");
        assertThat(over.get("remainingMg").asInt()).isZero();
    }

    @Test
    void duplicateWebhookDoesNotChangeCaffeine() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("dupcaf"));
        JsonNode order = placeOrder(customer, TWO_LATTES);
        String body = webhookBody(UUID.randomUUID().toString(), order.get("payment").get("reference").asText(),
                order.get("totalIdr").asLong(), "PAID");

        sendSignedWebhook(body).andExpect(jsonPath("$.result").value("APPLIED"));
        assertThat(caffeine(customer).get("todayMg").asInt()).isEqualTo(256);

        sendSignedWebhook(body).andExpect(status().isOk()).andExpect(jsonPath("$.result").value("DUPLICATE"));
        assertThat(caffeine(customer).get("todayMg").asInt()).isEqualTo(256);
    }

    @Test
    void eachCustomerSeesOnlyOwnCaffeineAndAdminIsRefused() throws Exception {
        MockHttpSession a = registerCustomer(uniqueEmail("cafa"));
        MockHttpSession b = registerCustomer(uniqueEmail("cafb"));
        payOrder(placeOrder(a, TWO_LATTES));
        assertThat(caffeine(b).get("todayMg").asInt()).isZero();
        mvc.perform(get("/api/caffeine").session(loginNewAdmin())).andExpect(status().isForbidden());
        mvc.perform(get("/api/caffeine")).andExpect(status().isUnauthorized());
    }
}
