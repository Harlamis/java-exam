package com.harlamis.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Collection;

// Authentication для API-ланцюга: це звичайний JwtAuthenticationToken, у якого principal — наш CurrentUser.
// Сирий токен лишається доступним через getToken() (знадобиться, щоб передати його в інший сервіс, Тема 10),
// а @AuthenticationPrincipal CurrentUser у контролерах працює як раніше.
public class CurrentUserAuthenticationToken extends JwtAuthenticationToken {

    private final CurrentUser currentUser;

    public CurrentUserAuthenticationToken(
            Jwt jwt, CurrentUser currentUser, Collection<? extends GrantedAuthority> authorities) {
        super(jwt, authorities, currentUser.username());
        this.currentUser = currentUser;
    }

    @Override
    public Object getPrincipal() {
        return currentUser;
    }
}
