package com.coffee.profile;

import com.coffee.TestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import static com.coffee.TestSupport.realCsrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProfileApiTest extends TestSupport {

    private static String profileJson(String name, int age, boolean lactoseIntolerant, int sweetness, String limit) {
        return """
                {"name":"%s","age":%d,"caffeineSensitivity":"HIGH","pregnant":false,
                 "lactoseIntolerant":%b,"limitsSugar":true,"dailyCaffeineLimitMg":%s,
                 "sweetness":%d,"bitterness":2,"acidity":3,"milkiness":5}"""
                .formatted(name, age, lactoseIntolerant, limit, sweetness);
    }

    @Test
    void newCustomerGetsDefaultProfile() throws Exception {
        MockHttpSession session = registerCustomer(uniqueEmail("def"));

        mvc.perform(get("/api/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Tester"))
                .andExpect(jsonPath("$.age").isEmpty())
                .andExpect(jsonPath("$.caffeineSensitivity").value("MEDIUM"))
                .andExpect(jsonPath("$.pregnant").value(false))
                .andExpect(jsonPath("$.lactoseIntolerant").value(false))
                .andExpect(jsonPath("$.limitsSugar").value(false))
                .andExpect(jsonPath("$.dailyCaffeineLimitMg").isEmpty())
                .andExpect(jsonPath("$.sweetness").value(3))
                .andExpect(jsonPath("$.bitterness").value(3))
                .andExpect(jsonPath("$.acidity").value(3))
                .andExpect(jsonPath("$.milkiness").value(3))
                .andExpect(jsonPath("$.complete").value(false));
    }

    @Test
    void putValidatesRanges() throws Exception {
        MockHttpSession session = registerCustomer(uniqueEmail("val"));

        mvc.perform(put("/api/profile").session(session).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("Ana", 25, true, 6, "null")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.fieldErrors.sweetness").exists());

        mvc.perform(put("/api/profile").session(session).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("Ana", 0, true, 4, "1001")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.age").exists())
                .andExpect(jsonPath("$.fieldErrors.dailyCaffeineLimitMg").exists());

        mvc.perform(put("/api/profile").session(session).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("Ana", 25, true, 4, "null")
                                .replace("\"HIGH\"", "\"EXTREME\"")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    void putThenGetReturnsNewValues() throws Exception {
        MockHttpSession session = registerCustomer(uniqueEmail("upd"));

        mvc.perform(put("/api/profile").session(session).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("Ana Maria", 25, true, 4, "250")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.complete").value(true));

        mvc.perform(get("/api/profile").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Ana Maria"))
                .andExpect(jsonPath("$.age").value(25))
                .andExpect(jsonPath("$.caffeineSensitivity").value("HIGH"))
                .andExpect(jsonPath("$.lactoseIntolerant").value(true))
                .andExpect(jsonPath("$.limitsSugar").value(true))
                .andExpect(jsonPath("$.dailyCaffeineLimitMg").value(250))
                .andExpect(jsonPath("$.sweetness").value(4))
                .andExpect(jsonPath("$.milkiness").value(5))
                .andExpect(jsonPath("$.complete").value(true));

        // the account name changed too
        mvc.perform(get("/api/auth/me").session(session))
                .andExpect(jsonPath("$.name").value("Ana Maria"));
    }

    @Test
    void eachCustomerSeesOnlyOwnProfile() throws Exception {
        MockHttpSession userA = registerCustomer(uniqueEmail("a"));
        MockHttpSession userB = registerCustomer(uniqueEmail("b"));

        mvc.perform(put("/api/profile").session(userA).with(realCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(profileJson("User A", 40, true, 5, "150")))
                .andExpect(status().isOk());

        mvc.perform(get("/api/profile").session(userB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Tester"))
                .andExpect(jsonPath("$.age").isEmpty())
                .andExpect(jsonPath("$.lactoseIntolerant").value(false))
                .andExpect(jsonPath("$.sweetness").value(3));

        mvc.perform(get("/api/profile").session(userA))
                .andExpect(jsonPath("$.name").value("User A"))
                .andExpect(jsonPath("$.age").value(40));
    }

    @Test
    void profileNeedsLogin() throws Exception {
        mvc.perform(get("/api/profile"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }
}
