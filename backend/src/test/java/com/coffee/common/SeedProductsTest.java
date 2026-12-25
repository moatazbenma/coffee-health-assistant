package com.coffee.common;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/** The Flyway seed has the products the contract asks for (section 4). */
@SpringBootTest
@ActiveProfiles("test")
class SeedProductsTest {

    @Autowired
    private JdbcTemplate jdbc;

    private int count(String where) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM products WHERE " + where, Integer.class);
    }

    @Test
    void seedProductsMatchTheContract() {
        assertThat(count("1 = 1")).isEqualTo(12);
        assertThat(count("name LIKE '%Decaf%' AND caffeine_mg <= 5")).isGreaterThanOrEqualTo(2);
        assertThat(count("contains_lactose = FALSE")).isGreaterThanOrEqualTo(4);
        assertThat(count("sugar_g > 20")).isGreaterThanOrEqualTo(2);
        assertThat(jdbc.queryForObject("SELECT COUNT(DISTINCT category) FROM products", Integer.class)).isEqualTo(5);
        assertThat(count("price_idr < 18000 OR price_idr > 45000")).isZero();
    }
}
