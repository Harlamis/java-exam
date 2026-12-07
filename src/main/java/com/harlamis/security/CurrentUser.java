package com.harlamis.security;

import java.util.Set;

// 📝 Для екзамену (Питання 4): CurrentUser — наш власний «знімок» користувача. Конвертер кладе його в Authentication
//   як principal, контролер дістає через @AuthenticationPrincipal і передає в сервіс.
//   Сервіс не залежить від Spring Security API і легко тестується: new CurrentUser(...) без жодних моків.
public record CurrentUser(String id, String username, Set<String> roles) {

    public CurrentUser {
        roles = Set.copyOf(roles);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean isAdmin() {
        return hasRole("ADMIN");
    }
}
