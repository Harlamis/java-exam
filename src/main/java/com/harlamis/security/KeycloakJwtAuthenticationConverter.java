package com.harlamis.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Set;

// 📝 Для екзамену (Питання 4, «що може піти не так»):
//   - стандартний конвертер Spring шукає ролі в claim "scope" з префіксом SCOPE_, а Keycloak кладе їх
//     у realm_access.roles;
//   - ролі КЛІЄНТА Keycloak лежать в іншому claim: resource_access.<client-id>.roles;
//   - Keycloak додає службові ролі (default-roles-<realm>, offline_access, uma_authorization),
//     вони теж стануть ROLE_*.
public class KeycloakJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {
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

        return new CurrentUserAuthenticationToken(jwt, principal, authorities);
    }
}
