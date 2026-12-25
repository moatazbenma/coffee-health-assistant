package com.coffee.recommendation;

import com.coffee.TestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.io.IOException;
import java.net.ServerSocket;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The REAL MlClient points at a local port where nothing listens (the ML service is "stopped"). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MlServiceDownTest extends TestSupport {

    @DynamicPropertySource
    static void mlIsDown(DynamicPropertyRegistry registry) throws IOException {
        int freePort;
        try (ServerSocket socket = new ServerSocket(0)) {
            freePort = socket.getLocalPort();
        }
        registry.add("app.ml.base-url", () -> "http://127.0.0.1:" + freePort);
    }

    @Test
    void recommendationsReturn503ButOrderingStillWorks() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("mldown"));
        putProfile(customer, "Down", 30, "MEDIUM", false, false, false, null);

        mvc.perform(post("/api/recommendations").session(customer).with(realCsrf()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.code").value("ML_UNAVAILABLE"))
                .andExpect(jsonPath("$.message").value(
                        "Recommendation service is unavailable right now. Please try again later. Ordering still works."))
                .andExpect(jsonPath("$.timestamp").isNotEmpty());
        // nothing invented and nothing saved
        mvc.perform(get("/api/recommendations/history").session(customer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        // the rest of the app still works
        mvc.perform(get("/api/products")).andExpect(status().isOk());
        mvc.perform(post("/api/orders").session(customer).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\":[{\"productId\":1,\"quantity\":1}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.payment.status").value("PENDING"));
        mvc.perform(get("/api/caffeine").session(customer)).andExpect(status().isOk());
    }
}
