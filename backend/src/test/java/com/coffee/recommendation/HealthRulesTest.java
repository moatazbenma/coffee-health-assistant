package com.coffee.recommendation;

import com.coffee.recommendation.HealthRules.Customer;
import com.coffee.recommendation.HealthRules.Drink;
import com.coffee.recommendation.HealthRules.Rule;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class HealthRulesTest {

    private final HealthRules rules = new HealthRules(20);

    private static final Customer NO_RULES = new Customer(false, false, 400);

    @Test
    void lactoseRuleOnlyForLactoseIntolerantCustomers() {
        Drink latte = new Drink(true, 128, 8);
        assertThat(rules.firstFailingRule(new Customer(true, false, 400), latte)).isEqualTo(Rule.LACTOSE);
        assertThat(rules.firstFailingRule(NO_RULES, latte)).isNull();
        assertThat(rules.firstFailingRule(new Customer(true, false, 400), new Drink(false, 128, 8))).isNull();
    }

    @Test
    void caffeineRuleRemovesOnlyDrinksAboveTheRemainingAmount() {
        Customer little = new Customer(false, false, 10);
        assertThat(rules.firstFailingRule(little, new Drink(false, 64, 0))).isEqualTo(Rule.CAFFEINE);
        assertThat(rules.firstFailingRule(little, new Drink(false, 10, 0))).isNull(); // exactly fits
        assertThat(rules.firstFailingRule(little, new Drink(false, 3, 0))).isNull();  // decaf
        assertThat(rules.firstFailingRule(new Customer(false, false, 0), new Drink(false, 3, 0)))
                .isEqualTo(Rule.CAFFEINE);
    }

    @Test
    void sugarRuleOnlyForCustomersWhoLimitSugar() {
        Customer limitsSugar = new Customer(false, true, 400);
        assertThat(rules.firstFailingRule(limitsSugar, new Drink(false, 10, 21))).isEqualTo(Rule.SUGAR);
        assertThat(rules.firstFailingRule(limitsSugar, new Drink(false, 10, 20))).isNull();
        assertThat(rules.firstFailingRule(NO_RULES, new Drink(false, 10, 30))).isNull();
    }

    @Test
    void theFirstFailingRuleCountsInTheOrderLactoseCaffeineSugar() {
        Customer all = new Customer(true, true, 0);
        assertThat(rules.firstFailingRule(all, new Drink(true, 128, 30))).isEqualTo(Rule.LACTOSE);
        assertThat(rules.firstFailingRule(all, new Drink(false, 128, 30))).isEqualTo(Rule.CAFFEINE);
        assertThat(rules.firstFailingRule(new Customer(true, true, 400), new Drink(false, 128, 30)))
                .isEqualTo(Rule.SUGAR);
    }
}
