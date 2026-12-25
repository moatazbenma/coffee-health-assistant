package com.coffee.common;

import com.coffee.MutableClock;
import com.coffee.TestClockConfig;
import com.coffee.auth.Role;
import com.coffee.auth.UserRepository;
import com.coffee.order.Order;
import com.coffee.order.OrderRepository;
import com.coffee.order.OrderStatus;
import com.coffee.payment.Payment;
import com.coffee.payment.PaymentEventRepository;
import com.coffee.payment.PaymentProvider;
import com.coffee.payment.PaymentRepository;
import com.coffee.payment.PaymentService;
import com.coffee.payment.PaymentStatus;
import com.coffee.product.ProductRepository;
import com.coffee.profile.ProfileRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** The seeder is switched off in tests, so this test builds it by hand and runs it once on an empty database. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestClockConfig.class)
class DataSeederTest {

    private static final ZoneId JAKARTA = ZoneId.of("Asia/Jakarta");

    @Autowired UserRepository users;
    @Autowired ProfileRepository profiles;
    @Autowired ProductRepository products;
    @Autowired OrderRepository orders;
    @Autowired PaymentRepository payments;
    @Autowired PaymentEventRepository paymentEvents;
    @Autowired PaymentService paymentService;
    @Autowired PaymentProvider paymentProvider;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired MutableClock clock;

    @Test
    @Transactional
    void seedsAccountsAndPastOrdersOnTheLastSixJakartaDays() {
        // 00:30 in Jakarta on 25 Dec is still 24 Dec in UTC: the days must follow Jakarta time
        clock.set(Instant.parse("2026-12-24T17:30:00Z"));
        LocalDate today = LocalDate.of(2026, 12, 25);

        DataSeeder seeder = new DataSeeder(users, profiles, products, orders, payments, paymentEvents,
                paymentService, paymentProvider, passwordEncoder, clock, "Asia/Jakarta", 15,
                "Admin@Seed.local", "seed-admin-pw", "customer@seed.local", "seed-customer-pw");
        seeder.run();
        seeder.run(); // second start: users exist, nothing is added

        assertThat(users.count()).isEqualTo(2);
        var customer = users.findByEmail("customer@seed.local").orElseThrow();
        assertThat(users.findByEmail("admin@seed.local").orElseThrow().getRole()).isEqualTo(Role.ADMIN);
        assertThat(passwordEncoder.matches("seed-customer-pw", customer.getPasswordHash())).isTrue();
        assertThat(profiles.findById(customer.getId()).orElseThrow().isComplete()).isTrue();

        List<Order> seeded = orders.findByUserIdOrderByCreatedAtDescIdDesc(customer.getId());
        assertThat(seeded).hasSize(7);
        List<Payment> paid = payments.findAll().stream().filter(p -> p.getStatus() == PaymentStatus.PAID).toList();
        assertThat(paid).hasSize(6);
        assertThat(paid).allSatisfy(p -> {
            assertThat(p.getPaidAt()).isNotNull();
            assertThat(p.getAmountIdr()).isEqualTo(p.getOrder().getTotalIdr()).isPositive();
            assertThat(p.getOrder().getStatus()).isEqualTo(OrderStatus.COMPLETED);
            assertThat(paymentEvents.countByPaymentId(p.getId())).isEqualTo(1);
        });
        assertThat(paid.stream().map(p -> LocalDate.ofInstant(p.getPaidAt(), JAKARTA)).distinct().sorted().toList())
                .containsExactly(today.minusDays(6), today.minusDays(5), today.minusDays(4),
                        today.minusDays(3), today.minusDays(2), today.minusDays(1));
        assertThat(payments.findAll().stream().filter(p -> p.getStatus() == PaymentStatus.FAILED).count())
                .isEqualTo(1);
    }
}
