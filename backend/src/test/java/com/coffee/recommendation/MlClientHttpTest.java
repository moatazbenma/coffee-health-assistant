package com.coffee.recommendation;

import com.coffee.TestSupport;
import com.fasterxml.jackson.databind.JsonNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The REAL MlClient against a tiny fake ML service (JDK HttpServer): slow answers, bad answers, and
 * exactly which data leaves the backend.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MlClientHttpTest extends TestSupport {

    /** The 15 features of contract section 9, in order. */
    private static final List<String> FEATURES = List.of("user_age", "user_caffeine_sensitivity", "user_sweetness",
            "user_bitterness", "user_acidity", "user_milkiness", "product_sweetness", "product_bitterness",
            "product_acidity", "product_milkiness", "product_caffeine_mg", "product_sugar_g",
            "product_contains_lactose", "past_orders_this_product", "past_orders_same_category");

    enum Mode { VALID, SLOW, WRONG_COUNT, OUT_OF_RANGE, ERROR_500 }

    private static volatile Mode mode = Mode.VALID;
    private static volatile String lastBody;

    private static final HttpServer SERVER = startServer();

    private static HttpServer startServer() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            server.createContext("/predict", MlClientHttpTest::handle);
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void handle(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        lastBody = body;
        int n = new com.fasterxml.jackson.databind.ObjectMapper().readTree(body).get("items").size();
        List<String> scores = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            scores.add(String.valueOf((i + 1.0) / (n + 1)));
        }
        int status = 200;
        switch (mode) {
            case SLOW -> sleep(3000);
            case WRONG_COUNT -> scores.remove(0);
            case OUT_OF_RANGE -> scores.set(0, "1.5");
            case ERROR_500 -> status = 500;
            default -> { }
        }
        byte[] answer = ("{\"scores\":[" + String.join(",", scores) + "],\"model\":\"mlp\"}")
                .getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, answer.length);
        exchange.getResponseBody().write(answer);
        exchange.close();
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    @DynamicPropertySource
    static void mlUrl(DynamicPropertyRegistry registry) {
        registry.add("app.ml.base-url", () -> "http://127.0.0.1:" + SERVER.getAddress().getPort());
    }

    @AfterAll
    static void stopServer() {
        SERVER.stop(0);
    }

    @BeforeEach
    void reset() {
        mode = Mode.VALID;
        lastBody = null;
    }

    private MockHttpSession customerWithProfile(String email, String name) throws Exception {
        MockHttpSession customer = registerCustomer(email);
        putProfile(customer, name, 30, "HIGH", false, false, false, null);
        return customer;
    }

    @Test
    void onlyThe15NumericFeaturesAreSent() throws Exception {
        String email = uniqueEmail("privacy");
        MockHttpSession customer = customerWithProfile(email, "Privacy Person");

        mvc.perform(post("/api/recommendations").session(customer).with(realCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations.length()").value(3));

        assertThat(lastBody).isNotNull();
        assertThat(lastBody).doesNotContain(email).doesNotContain("Privacy Person").doesNotContain("Tester")
                .doesNotContain("email").doesNotContain("name").doesNotContain("\"id\"");
        JsonNode sent = objectMapper.readTree(lastBody);
        List<String> topLevel = new ArrayList<>();
        sent.fieldNames().forEachRemaining(topLevel::add);
        assertThat(topLevel).containsExactly("items");
        assertThat(sent.get("items").size()).isEqualTo(12); // all available seed products
        for (JsonNode item : sent.get("items")) {
            List<String> keys = new ArrayList<>();
            item.fieldNames().forEachRemaining(keys::add);
            assertThat(keys).containsExactlyElementsOf(FEATURES);
            item.forEach(value -> assertThat(value.isInt()).isTrue());
            assertThat(item.get("user_age").asInt()).isEqualTo(30);
            assertThat(item.get("user_caffeine_sensitivity").asInt()).isEqualTo(2); // HIGH
        }
    }

    @Test
    void slowMlServiceGives503() throws Exception {
        MockHttpSession customer = customerWithProfile(uniqueEmail("slow"), "Slow");
        mode = Mode.SLOW;
        long start = System.nanoTime();
        mvc.perform(post("/api/recommendations").session(customer).with(realCsrf()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ML_UNAVAILABLE"));
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertThat(elapsedMs).isLessThan(3000); // gave up after the 2 s timeout, did not wait for the answer
    }

    @Test
    void badAnswersGive503() throws Exception {
        MockHttpSession customer = customerWithProfile(uniqueEmail("bad"), "Bad");
        for (Mode bad : new Mode[]{Mode.WRONG_COUNT, Mode.OUT_OF_RANGE, Mode.ERROR_500}) {
            mode = bad;
            mvc.perform(post("/api/recommendations").session(customer).with(realCsrf()))
                    .andExpect(status().isServiceUnavailable())
                    .andExpect(jsonPath("$.code").value("ML_UNAVAILABLE"));
        }
    }
}
