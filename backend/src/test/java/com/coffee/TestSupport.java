package com.coffee;

import com.coffee.auth.Role;
import com.coffee.auth.User;
import com.coffee.auth.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import jakarta.servlet.http.Cookie;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Instant;
import java.util.Arrays;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
}
