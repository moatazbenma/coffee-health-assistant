package com.coffee.recommendation;

import com.coffee.MutableClock;
import com.coffee.TestClockConfig;
import com.coffee.TestSupport;
import com.coffee.product.Product;
import com.coffee.product.ProductRepository;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Health rules run AFTER the model. The ML client is replaced by a stub with fixed scores:
 * the i-th product (in the order the service sends them) gets (i + 1) / (n + 1), so the last one scores highest.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestClockConfig.class)
class RecommendationApiTest extends TestSupport {

    @MockitoBean
    private MlClient mlClient;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private MutableClock clock;

    @BeforeEach
    void stubScoresAndClock() {
        clock.set(Instant.parse("2026-12-25T03:00:00Z"));
        when(mlClient.predict(anyList())).thenAnswer(inv -> {
            int n = inv.<List<?>>getArgument(0).size();
            return IntStream.range(0, n).mapToObj(i -> (i + 1.0) / (n + 1)).toList();
        });
    }

    private JsonNode recommend(MockHttpSession customer) throws Exception {
        return json(mvc.perform(post("/api/recommendations").session(customer).with(realCsrf()))
                .andExpect(status().isOk())
                .andReturn());
    }

    private List<Product> available() {
        return productRepository.findByAvailableTrueOrderByNameAsc();
    }

    private static List<Long> ids(JsonNode recommendations) {
        List<Long> ids = new ArrayList<>();
        recommendations.forEach(r -> ids.add(r.get("productId").asLong()));
        return ids;
    }

    private static void assertSortedByScore(JsonNode recommendations) {
        for (int i = 1; i < recommendations.size(); i++) {
            assertThat(recommendations.get(i).get("score").asDouble())
                    .isLessThanOrEqualTo(recommendations.get(i - 1).get("score").asDouble());
        }
    }

    @Test
    void topThreeSortedByScoreAndSavedInHistory() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("rec"));
        putProfile(customer, "Rec", 30, "MEDIUM", false, false, false, null);

        JsonNode result = recommend(customer);
        JsonNode recs = result.get("recommendations");
        List<Product> all = available();
        // no rule removes anything for this customer, so the 3 best stub scores are the last 3 products
        assertThat(ids(recs)).containsExactly(all.get(all.size() - 1).getId(), all.get(all.size() - 2).getId(),
                all.get(all.size() - 3).getId());
        assertSortedByScore(recs);
        assertThat(result.get("removedByRules").get("lactose").asInt()).isZero();
        assertThat(result.get("removedByRules").get("caffeine").asInt()).isZero();
        assertThat(result.get("removedByRules").get("sugar").asInt()).isZero();
        assertThat(result.get("message").isNull()).isTrue();
        assertThat(result.get("disclaimer").asText()).isEqualTo("General information only, not medical advice.");
        assertThat(recs.get(0).get("reason").asText()).contains("mg fits your remaining 400 mg today");

        clock.advance(Duration.ofMinutes(5));
        recommend(customer);

        JsonNode history = json(mvc.perform(get("/api/recommendations/history").session(customer))
                .andExpect(status().isOk()).andReturn());
        assertThat(history.size()).isEqualTo(2);
        assertThat(Instant.parse(history.get(0).get("createdAt").asText()))
                .isAfter(Instant.parse(history.get(1).get("createdAt").asText()));
        JsonNode firstRun = history.get(1);
        assertThat(firstRun.get("createdAt").asText()).isEqualTo(result.get("generatedAt").asText());
        assertThat(ids(firstRun.get("items"))).isEqualTo(ids(recs));
        for (int i = 0; i < 3; i++) {
            assertThat(firstRun.get("items").get(i).get("rank").asInt()).isEqualTo(i + 1);
            assertThat(firstRun.get("items").get(i).get("productName").asText())
                    .isEqualTo(recs.get(i).get("productName").asText());
        }
    }

    @Test
    void lactoseIntolerantGetsNoLactoseProducts() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("lact"));
        putProfile(customer, "Lact", 30, "MEDIUM", false, true, false, null);

        JsonNode result = recommend(customer);
        assertThat(result.get("recommendations").size()).isEqualTo(3);
        result.get("recommendations").forEach(r -> {
            assertThat(r.get("containsLactose").asBoolean()).isFalse();
            assertThat(r.get("reason").asText()).contains("lactose-free");
        });
        assertSortedByScore(result.get("recommendations"));
        long lactoseProducts = available().stream().filter(Product::isContainsLactose).count();
        assertThat(lactoseProducts).isPositive();
        assertThat(result.get("removedByRules").get("lactose").asLong()).isEqualTo(lactoseProducts);
    }

    @Test
    void nothingAboveTheRemainingCaffeineOfToday() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("cafrule"));
        putProfile(customer, "Caf", 30, "MEDIUM", false, false, false, 140);
        // Caffe Latte (128 mg) paid today: 12 mg remain
        payOrder(placeOrder(customer, "{\"items\":[{\"productId\":4,\"quantity\":1}]}"));

        JsonNode result = recommend(customer);
        JsonNode recs = result.get("recommendations");
        assertThat(recs.size()).isPositive();
        recs.forEach(r -> assertThat(r.get("caffeineMg").asInt()).isLessThanOrEqualTo(12));
        // decaf is still allowed
        List<String> names = new ArrayList<>();
        recs.forEach(r -> names.add(r.get("productName").asText()));
        assertThat(names).anyMatch(n -> n.startsWith("Decaf"));
        long aboveRemaining = available().stream().filter(p -> p.getCaffeineMg() > 12).count();
        assertThat(result.get("removedByRules").get("caffeine").asLong()).isEqualTo(aboveRemaining);
        assertThat(recs.get(0).get("reason").asText()).contains("fits your remaining 12 mg today");
    }

    @Test
    void customerWhoLimitsSugarGetsNothingAbove20g() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("sugar"));
        putProfile(customer, "Sugar", 30, "MEDIUM", false, false, true, null);

        JsonNode result = recommend(customer);
        assertThat(result.get("recommendations").size()).isEqualTo(3);
        result.get("recommendations").forEach(r -> {
            assertThat(r.get("sugarG").asInt()).isLessThanOrEqualTo(20);
            assertThat(r.get("reason").asText()).contains("low sugar (" + r.get("sugarG").asInt() + " g)");
        });
        long highSugar = available().stream().filter(p -> p.getSugarG() > 20).count();
        assertThat(result.get("removedByRules").get("sugar").asLong()).isEqualTo(highSugar);
    }

    @Test
    void whenNoProductPassesTheAnswerIsEmptyWithAMessage() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("none"));
        // lactose intolerant, personal limit 0 mg (every product has some caffeine), limits sugar
        putProfile(customer, "None", 30, "MEDIUM", false, true, true, 0);

        JsonNode result = recommend(customer);
        assertThat(result.get("recommendations").size()).isZero();
        assertThat(result.get("message").asText()).isEqualTo("No product passes your health rules right now.");
        long lactose = available().stream().filter(Product::isContainsLactose).count();
        JsonNode removed = result.get("removedByRules");
        assertThat(removed.get("lactose").asLong()).isEqualTo(lactose);
        assertThat(removed.get("lactose").asInt() + removed.get("caffeine").asInt() + removed.get("sugar").asInt())
                .isEqualTo(available().size());
        mvc.perform(get("/api/recommendations/history").session(customer))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void incompleteProfileIsRefusedWithoutCallingTheModel() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("noage"));
        mvc.perform(post("/api/recommendations").session(customer).with(realCsrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROFILE_INCOMPLETE"));
        verify(mlClient, never()).predict(anyList());
    }

    @Test
    void onlyCustomersCanAskForRecommendations() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        mvc.perform(post("/api/recommendations").session(admin).with(realCsrf())).andExpect(status().isForbidden());
        mvc.perform(get("/api/recommendations/history").session(admin)).andExpect(status().isForbidden());
        mvc.perform(post("/api/recommendations").with(realCsrf())).andExpect(status().isUnauthorized());
    }

    @Test
    void noDatabaseTransactionIsOpenDuringTheMlCall() throws Exception {
        AtomicBoolean transactionDuringMlCall = new AtomicBoolean(true);
        when(mlClient.predict(anyList())).thenAnswer(inv -> {
            transactionDuringMlCall.set(TransactionSynchronizationManager.isActualTransactionActive());
            int n = inv.<List<?>>getArgument(0).size();
            return IntStream.range(0, n).mapToObj(i -> (i + 1.0) / (n + 1)).toList();
        });
        MockHttpSession customer = registerCustomer(uniqueEmail("notx"));
        putProfile(customer, "NoTx", 30, "MEDIUM", false, false, false, null);

        JsonNode result = recommend(customer);

        assertThat(transactionDuringMlCall.get()).isFalse();
        assertThat(result.get("recommendations").size()).isEqualTo(3);
        // the history is still saved (in its own short transaction after the call)
        JsonNode history = json(mvc.perform(get("/api/recommendations/history").session(customer))
                .andExpect(status().isOk()).andReturn());
        assertThat(history.size()).isEqualTo(1);
        assertThat(history.get(0).get("items").size()).isEqualTo(3);
    }
}
