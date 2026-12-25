package com.coffee.recommendation;

/**
 * The health rules, applied AFTER the model (API contract section 7, step 3). Pure code, no Spring,
 * so it is easy to unit test. A product is removed by the FIRST rule that fails, in the order
 * lactose, caffeine, sugar.
 */
public class HealthRules {

    public enum Rule { LACTOSE, CAFFEINE, SUGAR }

    /** What the rules need to know about the customer. remainingCaffeineMg is already at least 0. */
    public record Customer(boolean lactoseIntolerant, boolean limitsSugar, int remainingCaffeineMg) {
    }

    /** What the rules need to know about one drink. */
    public record Drink(boolean containsLactose, int caffeineMg, int sugarG) {
    }

    private final int highSugarG;

    public HealthRules(int highSugarG) {
        this.highSugarG = highSugarG;
    }

    /** @return the first rule that removes the drink, or null if the drink passes all rules */
    public Rule firstFailingRule(Customer customer, Drink drink) {
        if (customer.lactoseIntolerant() && drink.containsLactose()) {
            return Rule.LACTOSE;
        }
        if (drink.caffeineMg() > customer.remainingCaffeineMg()) {
            return Rule.CAFFEINE;
        }
        if (customer.limitsSugar() && drink.sugarG() > highSugarG) {
            return Rule.SUGAR;
        }
        return null;
    }
}
