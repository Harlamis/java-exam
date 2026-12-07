package com.harlamis.exception;

import org.springframework.http.HttpStatus;

import java.time.Instant;

// Єдиний формат тіла помилки для всього API: і для винятків з контролерів (GlobalExceptionHandler),
// і для 401/403 від Spring Security (RestAuthEntryPoint, RestAccessDeniedHandler).
public record ApiError(int status, String error, String message, Instant timestamp) {

    public static ApiError of(HttpStatus status, String message) {
        return new ApiError(status.value(), status.getReasonPhrase(), message, Instant.now());
    }
}
