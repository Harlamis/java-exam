package com.harlamis.security;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class KeycloakRoles {
    private KeycloakRoles() {}

    public static Set<String> fromRealmAccess(Map<String, Object> realmAccess) {
        if (realmAccess == null) {
            return Set.of();
        }
        Object rolesObj = realmAccess.get("roles");
        if (!(rolesObj instanceof Collection<?> roles)) {
            return Set.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(String::toUpperCase)
                .collect(Collectors.toSet());
    }
}
