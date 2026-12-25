package com.coffee;

import com.coffee.auth.Role;
import com.coffee.auth.User;
import com.coffee.auth.UserRepository;
import com.coffee.payment.WebhookSigner;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Helpers shared by the API tests: register/login through the real endpoints and keep the session. */
public abstract class TestSupport {

    /**
     * Sends a CSRF token the same way the browser does: cookie XSRF-TOKEN plus the same value in header
     * X-XSRF-TOKEN. We do not use spring-security-test's csrf() because it permanently swaps the
     * filter's token repository for a session-based one, which would hide bugs in the real cookie setup.
     */
    public static RequestPostProcessor realCsrf() {
        return request -> {
            String token = UUID.randomUUID().toString();
            Cookie[] old = request.getCookies() == null ? new Cookie[0] : request.getCookies();
            Cookie[] cookies = Arrays.copyOf(old, old.length + 1);
            cookies[old.length] = new Cookie("XSRF-TOKEN", token);
            request.setCookies(cookies);
            request.addHeader("X-XSRF-TOKEN", token);
            return request;
        };
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected PasswordEncoder passwordEncoder;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected WebhookSigner webhookSigner;

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
    }

    /** Registers a new customer and returns the logged-in session. */
    protected MockHttpSession registerCustomer(String email) throws Exception {
        String body = """
                {"email":"%s","password":"secret123","name":"Tester"}""".formatted(email);
        MvcResult result = mvc.perform(post("/api/auth/register").with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    /** Creates an admin directly in the database (registration can never create one) and logs in. */
    protected MockHttpSession loginNewAdmin() throws Exception {
        String email = uniqueEmail("admin");
        userRepository.save(new User(email, passwordEncoder.encode("adminpass1"), "Admin", Role.ADMIN, Instant.now()));
        return login(email, "adminpass1");
    }

    protected MockHttpSession login(String email, String password) throws Exception {
        String body = """
                {"email":"%s","password":"%s"}""".formatted(email, password);
        MvcResult result = mvc.perform(post("/api/auth/login").with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    protected JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsByteArray());
    }

    /** Places an order (body like {"items":[...]}) and returns the OrderDto as JSON. */
    protected JsonNode placeOrder(MockHttpSession customer, String body) throws Exception {
        return json(mvc.perform(post("/api/orders").session(customer).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn());
    }

    /** Admin creates a product and returns its id. */
    protected long createProduct(MockHttpSession admin, String name, long priceIdr, int caffeineMg) throws Exception {
        String body = """
                {"name":"%s","description":"test product","category":"ESPRESSO","priceIdr":%d,
                 "caffeineMg":%d,"sugarG":5,"containsLactose":false,"sweetness":2,"bitterness":4,
                 "acidity":3,"milkiness":1,"available":true}""".formatted(name, priceIdr, caffeineMg);
        return json(mvc.perform(post("/api/admin/products").session(admin).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn()).get("id").asLong();
    }

    protected static String webhookBody(String eventId, String reference, long amountIdr, String status) {
        return """
                {"eventId":"%s","reference":"%s","amountIdr":%d,"status":"%s","occurredAt":"2026-12-25T03:05:00Z"}"""
                .formatted(eventId, reference, amountIdr, status);
    }

    /** Sends a webhook signed with the real secret, like the payment provider does (no session, no CSRF). */
    protected ResultActions sendSignedWebhook(String body) throws Exception {
        byte[] raw = body.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return mvc.perform(post("/api/payments/webhook")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Signature", webhookSigner.sign(raw))
                .content(raw));
    }

    /**
     * Saves a complete profile through PUT /api/profile. Flavor preferences: sweetness 3, bitterness 2,
     * acidity 2, milkiness 5. personalLimitMg may be null.
     */
    protected void putProfile(MockHttpSession customer, String name, int age, String sensitivity, boolean pregnant,
                              boolean lactoseIntolerant, boolean limitsSugar, Integer personalLimitMg)
            throws Exception {
        String body = """
                {"name":"%s","age":%d,"caffeineSensitivity":"%s","pregnant":%b,"lactoseIntolerant":%b,
                 "limitsSugar":%b,"dailyCaffeineLimitMg":%s,"sweetness":3,"bitterness":2,"acidity":2,"milkiness":5}"""
                .formatted(name, age, sensitivity, pregnant, lactoseIntolerant, limitsSugar, personalLimitMg);
        mvc.perform(put("/api/profile").session(customer).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    /** Pays an order (OrderDto JSON) with a correctly signed PAID webhook. */
    protected void payOrder(JsonNode order) throws Exception {
        sendSignedWebhook(webhookBody(UUID.randomUUID().toString(), order.get("payment").get("reference").asText(),
                order.get("totalIdr").asLong(), "PAID"))
                .andExpect(status().isOk());
    }
}
