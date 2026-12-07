package com.harlamis.controller;

// TODO [T2-3] сторінки /, /me, /admin-page → tutorial/task-2-security-ii/T2-3-web-controller.md

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class WebController {
    @GetMapping("/")
    public String home() {
        return "Public page";
    }

    @GetMapping("/me")
    public Map<String, Object> me(Authentication authentication) {
        return Map.of(
                "name", authentication.getName(),
                "principalType", authentication.getPrincipal().getClass().getSimpleName(),
                "authorities",
                        authentication.getAuthorities().stream()
                                .map(GrantedAuthority::getAuthority)
                                .sorted()
                                .toList());
    }

    @GetMapping("/admin-page")
    @PreAuthorize("hasRole('ADMIN')")
    public String adminPage() {
        return "Admin page";
    }
}
