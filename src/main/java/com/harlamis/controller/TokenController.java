package com.harlamis.controller;

import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

// Віддає Access Token, який застосунок отримав під час входу користувача через Keycloak.
// ⚠ Навчальне спрощення зі шаблону курсу: у справжньому застосунку токен не віддають у JavaScript.
//   Пояснення: tutorial/cheatsheet-security-template.md
@RestController
public class TokenController {

    @GetMapping("/ui/token")
    public Map<String, String> token(
            @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient authorizedClient) {
        return Map.of("access_token", authorizedClient.getAccessToken().getTokenValue());
    }
}
