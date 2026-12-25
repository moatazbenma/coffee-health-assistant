package com.coffee.common;

import com.coffee.auth.Role;
import com.coffee.auth.User;
import com.coffee.auth.UserRepository;
import com.coffee.order.Order;
import com.coffee.order.OrderItem;
import com.coffee.order.OrderRepository;
import com.coffee.order.OrderStatus;
import com.coffee.payment.Payment;
import com.coffee.payment.PaymentEvent;
import com.coffee.payment.PaymentEventRepository;
import com.coffee.payment.PaymentProvider;
import com.coffee.payment.PaymentRepository;
import com.coffee.payment.PaymentService;
import com.coffee.payment.PaymentStatus;
import com.coffee.profile.CaffeineSensitivity;
import com.coffee.profile.Profile;
import com.coffee.profile.ProfileRepository;
import com.coffee.product.Product;
import com.coffee.product.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Creates the local demo data on first start (only when the users table is empty):
 * an admin, a customer with a complete profile, and a few past orders of that customer
 * (6 PAID over the last 6 days in Asia/Jakarta time, plus 1 FAILED), so the charts are not empty.
 * Emails and passwords come from the SEED_* variables in .env. Not active in tests.
 */
@Component
@org.springframework.context.annotation.Profile("!test")
public class DataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    /** Past orders: days ago, local Jakarta time, then product name and quantity pairs. */
    private static final Object[][] PAST_ORDERS = {
            {6, "08:15", "Caffe Latte", 1, "Espresso", 1},
            {5, "09:40", "Iced Oat Latte", 2},
            {4, "14:05", "Americano", 1, "Hot Chocolate", 1},
            {3, "10:30", "Es Kopi Susu Gula Aren", 1, "Matcha Latte", 1, "Iced Lemon Tea", 1},
            {2, "08:50", "Cold Brew", 1},
            {1, "16:20", "Caramel Macchiato", 1, "Decaf Oat Latte", 1},
    };

    private final UserRepository users;
    private final ProfileRepository profiles;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final PaymentEventRepository paymentEvents;
    private final PaymentService paymentService;
    private final PaymentProvider paymentProvider;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final ZoneId zone;
    private final long expiryMinutes;
    private final String adminEmail;
    private final String adminPassword;
    private final String customerEmail;
    private final String customerPassword;

    public DataSeeder(UserRepository users, ProfileRepository profiles, ProductRepository products,
                      OrderRepository orders, PaymentRepository payments, PaymentEventRepository paymentEvents,
                      PaymentService paymentService, PaymentProvider paymentProvider,
                      PasswordEncoder passwordEncoder, Clock clock,
                      @Value("${app.caffeine.timezone}") String timezone,
                      @Value("${app.payment.expiry-minutes}") long expiryMinutes,
                      @Value("${app.seed.admin-email}") String adminEmail,
                      @Value("${app.seed.admin-password}") String adminPassword,
                      @Value("${app.seed.customer-email}") String customerEmail,
                      @Value("${app.seed.customer-password}") String customerPassword) {
        this.users = users;
        this.profiles = profiles;
        this.products = products;
        this.orders = orders;
        this.payments = payments;
        this.paymentEvents = paymentEvents;
        this.paymentService = paymentService;
        this.paymentProvider = paymentProvider;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
        this.zone = ZoneId.of(timezone);
        this.expiryMinutes = expiryMinutes;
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
        if (adminPassword.isBlank() || customerPassword.isBlank()) {
            throw new IllegalStateException(
                    "SEED_ADMIN_PASSWORD and SEED_CUSTOMER_PASSWORD must be set in .env (see .env.example)");
        }
        Instant now = Instant.now(clock);
        users.save(new User(adminEmail.trim().toLowerCase(), passwordEncoder.encode(adminPassword),
                "Admin", Role.ADMIN, now));
        User customer = users.save(new User(customerEmail.trim().toLowerCase(), passwordEncoder.encode(customerPassword),
                "Demo Customer", Role.CUSTOMER, now));

        Profile profile = Profile.defaults(customer.getId());
        profile.update(24, CaffeineSensitivity.MEDIUM, false, false, false, null, 4, 2, 2, 4);
        profiles.save(profile);

        seedPastOrders(customer);
        log.info("Seeded demo admin and customer accounts with past orders");
    }

    private void seedPastOrders(User customer) {
        Map<String, Product> byName = products.findAll().stream()
                .collect(Collectors.toMap(Product::getName, Function.identity()));
        LocalDate today = LocalDate.now(clock.withZone(zone));

        for (Object[] row : PAST_ORDERS) {
            Instant createdAt = today.minusDays((Integer) row[0])
                    .atTime(LocalTime.parse((String) row[1])).atZone(zone).toInstant();
            Order order = new Order(customer, createdAt);
            for (int i = 2; i < row.length; i += 2) {
                Product product = byName.get((String) row[i]);
                if (product == null) {
                    continue; // an admin renamed a seed product; just skip it
                }
                order.addItem(new OrderItem(product.getId(), product.getName(), (Integer) row[i + 1],
                        product.getPriceIdr(), product.getCaffeineMg()));
            }
            if (order.getItems().isEmpty()) {
                continue;
            }
            order.setStatus(OrderStatus.COMPLETED);
            orders.save(order);
            Payment payment = newPayment(order, createdAt);
            Instant paidAt = createdAt.plusSeconds(90);
            payment.markPaid(paidAt);
            payments.save(payment);
            // Same as a real paid payment: one applied webhook event per PAID payment.
            paymentEvents.save(new PaymentEvent(UUID.randomUUID().toString(), payment.getId(),
                    PaymentStatus.PAID, paidAt));
        }

        // One failed payment (yesterday), so the "payments by status" chart shows FAILED too.
        Product latte = byName.get("Caffe Latte");
        if (latte != null) {
            Instant createdAt = today.minusDays(1).atTime(LocalTime.of(11, 0)).atZone(zone).toInstant();
            Order order = new Order(customer, createdAt);
            order.addItem(new OrderItem(latte.getId(), latte.getName(), 1, latte.getPriceIdr(), latte.getCaffeineMg()));
            order.setStatus(OrderStatus.CANCELLED);
            orders.save(order);
            Payment payment = newPayment(order, createdAt);
            payment.markFailed();
            payments.save(payment);
            paymentEvents.save(new PaymentEvent(UUID.randomUUID().toString(), payment.getId(),
                    PaymentStatus.FAILED, createdAt.plusSeconds(60)));
        }
    }

    private Payment newPayment(Order order, Instant createdAt) {
        String reference = paymentService.newReference();
        return new Payment(order, reference, order.getTotalIdr(),
                paymentProvider.createQrPayload(reference, order.getTotalIdr()),
                createdAt, createdAt.plusSeconds(expiryMinutes * 60));
    }
}
