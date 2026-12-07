package com.harlamis.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

// TODO [T3-1] тести KeycloakRoles → tutorial/topic-3-unit-testing/T3-1-first-unit-tests.md

class KeycloakRolesTest {
    static Stream<Map<String, Object>> fromRealmAccess_nullishRoles_provider() {
        return Stream.of(Map.of("roles", Arrays.asList((Object) null)), Map.of(), Map.of("roles", "Admin"));
    }

    @ParameterizedTest
    @MethodSource("fromRealmAccess_nullishRoles_provider")
    @NullSource
    void fromRealmAccess_nullishRoles_returnsEmptySet(Map<String, Object> realmAccess) {

        // Act

        Set<String> roles = KeycloakRoles.fromRealmAccess(realmAccess);

        // Assert

        assertThat(roles).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"admin, user", "Admin, user", "ADMIN, USER"})
    void fromRealmAccess_rolesInAnyCase_returnsUpperCase(String role1, String role2) {
        // Arrange
        Map<String, Object> realmAccess = Map.of("roles", List.of(role1, role2));

        // Act
        Set<String> roles = KeycloakRoles.fromRealmAccess(realmAccess);

        // Assert

        assertThat(roles).containsExactlyInAnyOrder("ADMIN", "USER");
    }

    @Test
    void fromRealmAccess_rolesWithNumericValues_returnsRolesWithoutNumericValues() {
        // Arrange
        Map<String, Object> realmAccess = Map.of("roles", List.of(456, "USER"));

        // Act
        Set<String> roles = KeycloakRoles.fromRealmAccess(realmAccess);

        // Assert
        assertThat(roles).containsExactly("USER");
    }

    @Test
    void fromRealmAccess_duplicateRoles_returnsUniqueRoles() {
        // Arrange
        Map<String, Object> realmAccess = Map.of("roles", List.of("ADMIN", "USER", "ADMIn"));

        // Act
        Set<String> roles = KeycloakRoles.fromRealmAccess(realmAccess);

        // Assert
        assertThat(roles).containsExactlyInAnyOrder("ADMIN", "USER");
    }
}
