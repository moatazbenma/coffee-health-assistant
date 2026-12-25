package com.coffee.product;

import com.coffee.TestSupport;
import com.coffee.recommendation.RecommendationHistory;
import com.coffee.recommendation.RecommendationHistoryRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import java.time.Instant;

import static com.coffee.TestSupport.realCsrf;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductApiTest extends TestSupport {

    @Autowired
    private RecommendationHistoryRepository recommendationHistory;

    @Test
    void publicMenuFiltersByCategoryAndRejectsUnknownCategory() throws Exception {
        mvc.perform(get("/api/products").param("category", "TEA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].category", everyItem(is("TEA"))))
                .andExpect(jsonPath("$[*].name", hasItem("Matcha Latte")));

        mvc.perform(get("/api/products").param("category", "BEER"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        mvc.perform(get("/api/products/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(5))
                .andExpect(jsonPath("$[0]").value("ESPRESSO"));
    }

    @Test
    void unavailableProductIsHiddenFromCustomersButVisibleToAdmin() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        long id = createProduct(admin, "Hidden Brew", 25000, 90);

        mvc.perform(get("/api/products/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.priceIdr").value(25000));

        mvc.perform(patch("/api/admin/products/" + id + "/availability").session(admin).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));

        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(get("/api/products")).andExpect(jsonPath("$[*].id", not(hasItem((int) id))));
        mvc.perform(get("/api/admin/products").session(admin)).andExpect(jsonPath("$[*].id", hasItem((int) id)));
    }

    @Test
    void adminProductBodyIsValidated() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        String body = """
                {"name":"","description":"x","category":"TEA","priceIdr":0,"caffeineMg":1001,"sugarG":5,
                 "containsLactose":false,"sweetness":6,"bitterness":1,"acidity":1,"milkiness":1,"available":true}""";
        mvc.perform(post("/api/admin/products").session(admin).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.priceIdr").exists())
                .andExpect(jsonPath("$.fieldErrors.caffeineMg").exists())
                .andExpect(jsonPath("$.fieldErrors.sweetness").exists());
    }

    @Test
    void customerCannotUseAdminProductEndpoints() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("cust"));
        String body = """
                {"name":"Free Coffee","description":"","category":"TEA","priceIdr":1,"caffeineMg":0,"sugarG":0,
                 "containsLactose":false,"sweetness":1,"bitterness":1,"acidity":1,"milkiness":1,"available":true}""";

        mvc.perform(get("/api/admin/products").session(customer)).andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/products").session(customer).with(realCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(put("/api/admin/products/1").session(customer).with(realCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isForbidden());
        mvc.perform(patch("/api/admin/products/1/availability").session(customer).with(realCsrf())
                .contentType(MediaType.APPLICATION_JSON).content("{\"available\":false}"))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/admin/products/1").session(customer).with(realCsrf()))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/products/1")).andExpect(jsonPath("$.available").value(true));
    }

    @Test
    void productWithoutOrdersCanBeDeletedButOneWithOrdersCannot() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        long unused = createProduct(admin, "Unused Brew", 20000, 50);
        mvc.perform(delete("/api/admin/products/" + unused).session(admin).with(realCsrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/products/" + unused)).andExpect(status().isNotFound());

        long ordered = createProduct(admin, "Ordered Brew", 20000, 50);
        MockHttpSession customer = registerCustomer(uniqueEmail("buyer"));
        placeOrder(customer, "{\"items\":[{\"productId\":%d,\"quantity\":1}]}".formatted(ordered));

        mvc.perform(delete("/api/admin/products/" + ordered).session(admin).with(realCsrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_HAS_ORDERS"));
        mvc.perform(get("/api/products/" + ordered)).andExpect(status().isOk());
    }

    @Test
    void productWithRecommendationHistoryButNoOrdersCannotBeDeleted() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        long recommended = createProduct(admin, "Recommended Brew", 20000, 50);
        String email = uniqueEmail("histowner");
        registerCustomer(email);
        long userId = userRepository.findByEmail(email).orElseThrow().getId();
        recommendationHistory.save(new RecommendationHistory(userId, Instant.parse("2026-12-25T03:00:00Z"), 1,
                recommended, 0.9, "Test reason"));

        mvc.perform(delete("/api/admin/products/" + recommended).session(admin).with(realCsrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PRODUCT_HAS_ORDERS"));
        mvc.perform(get("/api/products/" + recommended)).andExpect(status().isOk());
    }
}
