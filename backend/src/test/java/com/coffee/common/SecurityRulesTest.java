package com.coffee.common;

import com.coffee.TestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The backend checks roles itself (API contract section 1.4). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityRulesTest extends TestSupport {

    @Test
    void customerCannotOpenAdminEndpoints() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("cust"));

        for (String path : new String[]{"/api/admin/products", "/api/admin/orders", "/api/admin/analytics"}) {
            mvc.perform(get(path).session(customer))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        }
    }

    @Test
    void anonymousUserGets401OnAdminEndpoints() throws Exception {
        mvc.perform(get("/api/admin/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void adminPassesTheSecurityRuleForAdminPaths() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        mvc.perform(get("/api/admin/products").session(admin)).andExpect(status().isOk());
        mvc.perform(get("/api/admin/orders").session(admin)).andExpect(status().isOk());
        // The analytics controller comes in Phase 4: the security rule already lets the admin through (404, not 403).
        mvc.perform(get("/api/admin/analytics").session(admin))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void adminCannotSeeHealthProfile() throws Exception {
        MockHttpSession admin = loginNewAdmin();
        mvc.perform(get("/api/profile").session(admin))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void unknownApiPathIsDeniedByDefault() throws Exception {
        MockHttpSession customer = registerCustomer(uniqueEmail("cust"));
        mvc.perform(get("/api/something-else").session(customer))
                .andExpect(status().isForbidden());
    }
}
