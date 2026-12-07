package com.harlamis.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.harlamis.exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationEntryPoint;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

// Відповідь API-ланцюга, коли користувач НЕ автентифікований: токена немає або він невалідний. Статус 401.
@Component
@RequiredArgsConstructor
public class RestAuthEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    // Стандартна точка входу resource server: ставить 401 і заголовок WWW-Authenticate з причиною
    // (наприклад, що токен прострочений). Її поведінку зберігаємо і лише додаємо JSON-тіло.
    private final BearerTokenAuthenticationEntryPoint delegate = new BearerTokenAuthenticationEntryPoint();

    @Override
    public void commence(
            HttpServletRequest request, HttpServletResponse response, AuthenticationException authException)
            throws IOException {
        delegate.commence(request, response, authException);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(
                response.getWriter(), ApiError.of(HttpStatus.UNAUTHORIZED, "Missing or invalid access token"));
    }
}
