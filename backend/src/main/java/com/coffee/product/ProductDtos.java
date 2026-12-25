package com.coffee.product;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the product endpoints (API contract section 4). */
public final class ProductDtos {

    private ProductDtos() {
    }

    public record ProductDto(
            Long id,
            String name,
            String description,
            Category category,
            long priceIdr,
            int caffeineMg,
            int sugarG,
            boolean containsLactose,
            int sweetness,
            int bitterness,
            int acidity,
            int milkiness,
            boolean available) {

        public static ProductDto from(Product p) {
            return new ProductDto(p.getId(), p.getName(), p.getDescription(), p.getCategory(), p.getPriceIdr(),
                    p.getCaffeineMg(), p.getSugarG(), p.isContainsLactose(), p.getSweetness(), p.getBitterness(),
                    p.getAcidity(), p.getMilkiness(), p.isAvailable());
        }
    }

    /** Body of POST and PUT /api/admin/products: a ProductDto without id. */
    public record ProductRequest(
            @NotBlank @Size(min = 1, max = 80) String name,
            @Size(max = 300) String description,
            @NotNull Category category,
            @NotNull @Min(1) @Max(10_000_000) Long priceIdr,
            @NotNull @Min(0) @Max(1000) Integer caffeineMg,
            @NotNull @Min(0) @Max(200) Integer sugarG,
            @NotNull Boolean containsLactose,
            @NotNull @Min(1) @Max(5) Integer sweetness,
            @NotNull @Min(1) @Max(5) Integer bitterness,
            @NotNull @Min(1) @Max(5) Integer acidity,
            @NotNull @Min(1) @Max(5) Integer milkiness,
            @NotNull Boolean available) {
    }

    public record AvailabilityRequest(@NotNull Boolean available) {
    }
}
