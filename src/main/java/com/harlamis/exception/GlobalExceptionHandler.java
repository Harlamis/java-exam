package com.harlamis.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.stream.Collectors;

// Перетворює винятки з контролерів на відповіді у форматі ApiError.
// Шпаргалка: tutorial/cheatsheet-security-template.md
//
// Базовий клас ResponseEntityExceptionHandler уже вміє обробляти стандартні винятки Spring MVC
// (невідомий шлях, непідтримуваний метод, зіпсований JSON, неправильний тип параметра) і знає їхні статуси.
// Ми лише міняємо формат тіла на свій.
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(OrderNotFoundException.class)
    public ResponseEntity<Object> handleNotFound(OrderNotFoundException ex) {
        return respond(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    // Винятки безпеки НЕ обробляємо тут, а кидаємо далі. Тоді їх перехоплює ExceptionTranslationFilter
    // і відповідає так, як налаштовано для ланцюга: JSON в API, сторінка або редірект на логін у браузері.
    // Без цього методу їх з'їв би загальний обробник нижче, і @PreAuthorize давав би 500 замість 403.
    // OAuth2AuthorizationException сюди ж: її кидає @RegisteredOAuth2AuthorizedClient, коли в сесії немає токена
    // Keycloak (вхід був через форму), і фільтр OAuth2 у відповідь відправляє користувача на вхід через Keycloak.
    @ExceptionHandler({
        AccessDeniedException.class,
        AuthenticationException.class,
        OAuth2AuthorizationException.class
    })
    public void rethrowSecurityExceptions(RuntimeException ex) {
        throw ex;
    }

    // Усе несподіване: деталі пишемо в лог, клієнту віддаємо загальне повідомлення без внутрішніх подробиць.
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
    }

    // @Valid не пройшов: збираємо повідомлення по полях, наприклад "amount: must not be null".
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(error -> error.getField() + ": " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return respond(HttpStatus.BAD_REQUEST, message);
    }

    // Сюди сходяться всі стандартні винятки Spring MVC. Статус лишаємо той, що визначив Spring.
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
        HttpStatus status = HttpStatus.valueOf(statusCode.value());
        String message = body instanceof ProblemDetail problem && problem.getDetail() != null
                ? problem.getDetail()
                : status.getReasonPhrase();
        return ResponseEntity.status(status).headers(headers).body(ApiError.of(status, message));
    }

    private ResponseEntity<Object> respond(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ApiError.of(status, message));
    }
}
