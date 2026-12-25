package com.coffee.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Request and response bodies of the auth endpoints (API contract section 2). */
public final class AuthDtos {

    private AuthDtos() {
    }

    /**
     * Any "role" field sent by the browser is ignored because it is not part of this record.
     * The password limit is 72 characters AND 72 UTF-8 bytes (the BCrypt maximum).
     */
    public record RegisterRequest(
            @NotBlank @Email @Size(max = 120) String email,
            @NotNull @Size(min = 8, max = 72) @MaxUtf8Bytes(72) String password,
            @NotBlank @Size(min = 1, max = 80) String name) {
    }

    public record LoginRequest(
            @NotBlank String email,
            @NotBlank String password) {
    }

    public record UserDto(Long id, String email, String name, Role role) {
        public static UserDto from(User user) {
            return new UserDto(user.getId(), user.getEmail(), user.getName(), user.getRole());
        }
    }

    public record CsrfDto(String headerName, String token) {
    }
}
