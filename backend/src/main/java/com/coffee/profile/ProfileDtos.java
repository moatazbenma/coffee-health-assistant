package com.coffee.profile;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the profile endpoints (API contract section 3). */
public final class ProfileDtos {

    private ProfileDtos() {
    }

    public record ProfileDto(
            String name,
            Integer age,
            CaffeineSensitivity caffeineSensitivity,
            boolean pregnant,
            boolean lactoseIntolerant,
            boolean limitsSugar,
            Integer dailyCaffeineLimitMg,
            int sweetness,
            int bitterness,
            int acidity,
            int milkiness,
            boolean complete) {

        public static ProfileDto from(String name, Profile p) {
            return new ProfileDto(name, p.getAge(), p.getCaffeineSensitivity(), p.isPregnant(),
                    p.isLactoseIntolerant(), p.isLimitsSugar(), p.getDailyCaffeineLimitMg(),
                    p.getSweetness(), p.getBitterness(), p.getAcidity(), p.getMilkiness(), p.isComplete());
        }
    }

    public record ProfileUpdateRequest(
            @NotBlank @Size(min = 1, max = 80) String name,
            @NotNull @Min(1) @Max(120) Integer age,
            @NotNull CaffeineSensitivity caffeineSensitivity,
            @NotNull Boolean pregnant,
            @NotNull Boolean lactoseIntolerant,
            @NotNull Boolean limitsSugar,
            @Min(0) @Max(1000) Integer dailyCaffeineLimitMg,
            @NotNull @Min(1) @Max(5) Integer sweetness,
            @NotNull @Min(1) @Max(5) Integer bitterness,
            @NotNull @Min(1) @Max(5) Integer acidity,
            @NotNull @Min(1) @Max(5) Integer milkiness) {
    }
}
