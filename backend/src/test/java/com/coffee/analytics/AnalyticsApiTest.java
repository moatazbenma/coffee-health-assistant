package com.coffee.analytics;

import com.coffee.TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Admin analytics (API contract section 10): totals only. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AnalyticsApiTest extends TestSupport {

    private JsonNode analytics(MockHttpSession admin) throws Exception {
        return json(mvc.perform(get("/api/admin/analytics").session(admin))
                .andExpect(status().isOk())
                .andReturn());
    }

    @Test
    void totalsIncludeANewlyPaidOrder() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        MockHttpSession customer = registerCustomer(uniqueEmail("sale"));
        JsonNode before = analytics(admin);

        JsonNode order = placeOrder(customer, "{\"items\":[{\"productId\":8,\"quantity\":3}]}"); // Cold Brew
        long total = order.get("totalIdr").asLong();
        JsonNode pending = analytics(admin);
        assertThat(pending.get("paymentsByStatus").get("PENDING").asLong())
                .isEqualTo(before.get("paymentsByStatus").get("PENDING").asLong() + 1);
        assertThat(pending.get("totalPaidSalesIdr").asLong()).isEqualTo(before.get("totalPaidSalesIdr").asLong());

        payOrder(order);
        JsonNode after = analytics(admin);
        assertThat(after.get("totalPaidSalesIdr").asLong())
                .isEqualTo(before.get("totalPaidSalesIdr").asLong() + total);
        assertThat(after.get("paidOrderCount").asLong()).isEqualTo(before.get("paidOrderCount").asLong() + 1);

        JsonNode statuses = after.get("paymentsByStatus");
        List<String> keys = new ArrayList<>();
        statuses.fieldNames().forEachRemaining(keys::add);
        assertThat(keys).containsExactlyInAnyOrder("PENDING", "PAID", "FAILED", "EXPIRED");
        assertThat(statuses.get("PAID").asLong()).isEqualTo(before.get("paymentsByStatus").get("PAID").asLong() + 1);

        JsonNode days = after.get("salesPerDay");
        assertThat(days.size()).isEqualTo(7);
        String today = LocalDate.ofInstant(Instant.now(), ZoneId.of("Asia/Jakarta")).toString();
        assertThat(days.get(6).get("date").asText()).isEqualTo(today);
        assertThat(days.get(6).get("totalIdr").asLong())
                .isEqualTo(before.get("salesPerDay").get(6).get("totalIdr").asLong() + total);

        JsonNode top = after.get("topProducts");
        assertThat(top.size()).isBetween(1, 5);
        JsonNode coldBrew = null;
        for (JsonNode p : top) {
            if (p.get("productId").asLong() == 8) {
                coldBrew = p;
            }
        }
        assertThat(coldBrew).isNotNull();
        assertThat(coldBrew.get("productName").asText()).isEqualTo("Cold Brew");
        assertThat(coldBrew.get("quantity").asLong()).isGreaterThanOrEqualTo(3);
        assertThat(coldBrew.get("revenueIdr").asLong()).isGreaterThanOrEqualTo(total);
        for (int i = 1; i < top.size(); i++) {
            assertThat(top.get(i).get("quantity").asLong()).isLessThanOrEqualTo(top.get(i - 1).get("quantity").asLong());
        }
        assertThat(after.get("recommendationCounts").isArray()).isTrue();

        // totals only: no customer details or health data
        String raw = after.toString();
        assertThat(raw).doesNotContain("@").doesNotContain("Tester").doesNotContain("lactose");
    }

    @Test
    void customersCannotSeeAnalytics() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("nosee"));
        mvc.perform(get("/api/admin/analytics").session(customer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/admin/analytics")).andExpect(status().isUnauthorized());
    }
}
