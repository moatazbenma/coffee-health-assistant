package com.coffee.common;

import com.coffee.auth.Role;
import com.coffee.auth.User;
import com.coffee.auth.UserRepository;
import com.coffee.profile.CaffeineSensitivity;
import com.coffee.profile.Profile;
import com.coffee.profile.ProfileRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;

/**
 * Creates the local demo accounts on first start (only when the users table is empty).
 * Emails and passwords come from the SEED_* variables in .env. Not active in tests.
 */
@Component
@org.springframework.context.annotation.Profile("!test")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final String adminEmail;
    private final String adminPassword;
    private final String customerEmail;
    private final String customerPassword;

    public DataSeeder(UserRepository users, ProfileRepository profiles, PasswordEncoder passwordEncoder, Clock clock,
                      @Value("${app.seed.admin-email}") String adminEmail,
                      @Value("${app.seed.admin-password}") String adminPassword,
                      @Value("${app.seed.customer-email}") String customerEmail,
                      @Value("${app.seed.customer-password}") String customerPassword) {
        this.users = users;
        this.profiles = profiles;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
        this.customerEmail = customerEmail;
        this.customerPassword = customerPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (users.count() > 0) {
            return;
        }
        Instant now = Instant.now(clock);
        users.save(new User(adminEmail.trim().toLowerCase(), passwordEncoder.encode(adminPassword),
                "Admin", Role.ADMIN, now));
        User customer = users.save(new User(customerEmail.trim().toLowerCase(), passwordEncoder.encode(customerPassword),
                "Demo Customer", Role.CUSTOMER, now));

        Profile profile = Profile.defaults(customer.getId());
        profile.update(24, CaffeineSensitivity.MEDIUM, false, false, false, null, 4, 2, 2, 4);
        profiles.save(profile);

        // TODO (Phase 3): add ~6 past PAID orders over the last 6 days plus one FAILED payment
        // for the demo customer, so caffeine and analytics charts are not empty (API contract section 11).

        log.info("Seeded demo admin and customer accounts");
    }
}
