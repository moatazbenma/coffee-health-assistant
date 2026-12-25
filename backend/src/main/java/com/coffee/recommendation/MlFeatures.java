package com.coffee.recommendation;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * One feature row for ML POST /predict (API contract section 9), in the contract's order.
 * Only numbers: no names, emails, user ids or product ids are ever sent.
 */
public record MlFeatures(
        @JsonProperty("user_age") int userAge,
        @JsonProperty("user_caffeine_sensitivity") int userCaffeineSensitivity,
        @JsonProperty("user_sweetness") int userSweetness,
        @JsonProperty("user_bitterness") int userBitterness,
        @JsonProperty("user_acidity") int userAcidity,
        @JsonProperty("user_milkiness") int userMilkiness,
        @JsonProperty("product_sweetness") int productSweetness,
        @JsonProperty("product_bitterness") int productBitterness,
        @JsonProperty("product_acidity") int productAcidity,
        @JsonProperty("product_milkiness") int productMilkiness,
        @JsonProperty("product_caffeine_mg") int productCaffeineMg,
        @JsonProperty("product_sugar_g") int productSugarG,
        @JsonProperty("product_contains_lactose") int productContainsLactose,
        @JsonProperty("past_orders_this_product") int pastOrdersThisProduct,
        @JsonProperty("past_orders_same_category") int pastOrdersSameCategory) {
}
