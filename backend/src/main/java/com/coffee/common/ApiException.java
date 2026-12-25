package com.coffee.common;

import org.springframework.http.HttpStatus;

import java.util.Map;

/** Business error that becomes an {@link ApiError} with the given status and code. */
public class ApiException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    /** Only for VALIDATION_ERROR thrown by a service (null otherwise). */
    private final Map<String, String> fieldErrors;

    public ApiException(HttpStatus status, String code, String message) {
        this(status, code, message, null);
    }

    private ApiException(HttpStatus status, String code, String message, Map<String, String> fieldErrors) {
        super(message);
        this.status = status;
        this.code = code;
        this.fieldErrors = fieldErrors;
    }

    /** A 400 VALIDATION_ERROR found by business code (not by bean validation), e.g. a merged quantity. */
    public static ApiException validation(String message, Map<String, String> fieldErrors) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message, Map.copyOf(fieldErrors));
    }

    public static ApiException notFound(String message) {
        return new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Map<String, String> getFieldErrors() {
        return fieldErrors;
    }
}
