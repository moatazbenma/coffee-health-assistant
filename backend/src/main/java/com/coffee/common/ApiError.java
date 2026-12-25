package com.coffee.common;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.Map;

/** The one error body used for every 4xx/5xx response (API contract section 1.2). */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiError(int status, String code, String message, Instant timestamp, Map<String, String> fieldErrors) {

    public static ApiError of(int status, String code, String message) {
        return new ApiError(status, code, message, Instant.now(), null);
    }

    public static ApiError validation(String message, Map<String, String> fieldErrors) {
        return new ApiError(400, "VALIDATION_ERROR", message, Instant.now(), fieldErrors);
    }
}
