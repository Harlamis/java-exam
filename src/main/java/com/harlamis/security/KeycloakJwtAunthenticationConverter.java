package com.harlamis.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.*;
import java.util.stream.Collectors;

public class KeycloakJwtAunthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<String> roles = KeycloakRoles.fromRealmAccess(jwt.getClaimAsMap("realm_access"));
        String currentUser = jwt.getClaimAsString("preferred_username");
        if (currentUser == null || currentUser.isBlank()) {
            currentUser = jwt.getSubject();
        }
        List<SimpleGrantedAuthority> authorities = roles.stream()
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();

        CurrentUser principal = new CurrentUser(jwt.getSubject(), currentUser, roles);

        // 📝 Для екзамену: другий аргумент, credentials, — сирий Jwt. Знадобиться, якщо треба передати токен далі
        //   в інший сервіс (Тема 10, Feign). Альтернатива — JwtAuthenticationToken(jwt, authorities, name): там
        // principal = Jwt.
        //   Ми обрали UsernamePasswordAuthenticationToken, щоб principal був нашим CurrentUser.
        return UsernamePasswordAuthenticationToken.authenticated(principal, jwt, authorities);
    }

    // 📝 Для екзамену (Питання 4, «що може піти не так»):
    //   - стандартний конвертер Spring шукає ролі в claim "scope" з префіксом SCOPE_, а Keycloak кладе їх у
    // realm_access.roles;
    //   - ролі КЛІЄНТА Keycloak лежать в іншому claim: resource_access.<client-id>.roles;
    //   - Keycloak додає службові ролі (default-roles-<realm>, offline_access, uma_authorization), вони теж стануть
    // ROLE_*.
    private Collection<? extends GrantedAuthority> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null) {
            return Collections.emptyList();
        }
        Object rolesObj = realmAccess.get("roles");
        if (!(rolesObj instanceof Collection<?> roles)) {
            return Collections.emptyList();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()))
                .toList();
    }
}
