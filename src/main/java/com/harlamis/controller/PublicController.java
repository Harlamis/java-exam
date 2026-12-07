package com.harlamis.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// Публічна частина API: доступна без токена завдяки правилу permitAll у SecurityConfig.
@RestController
@RequestMapping("/api/v1/public")
public class PublicController {

    @GetMapping("/ping")
    public String ping() {
        return "pong (no auth required)";
    }
}
