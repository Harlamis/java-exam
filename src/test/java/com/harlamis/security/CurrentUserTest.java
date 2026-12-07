package com.harlamis.security;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// TODO [T3-1] тести CurrentUser → tutorial/topic-3-unit-testing/T3-1-first-unit-tests.md
class CurrentUserTest {
    private static Stream<Arguments> userRolesProvider() {
        return Stream.of(Arguments.of(Set.of("ADMIN"), true), Arguments.of(Set.of("USER"), false));
    }

    @Test
    void currentUser_hasRole_returnsRolePresence() {
        // Arrange
        CurrentUser currentUser = new CurrentUser("id-01", "bob", Set.of("USER"));

        // Act + Assert

        assertThat(currentUser.hasRole("USER")).isTrue();
        assertThat(currentUser.hasRole("ADMIN")).isFalse();
    }

    @ParameterizedTest
    @MethodSource("userRolesProvider")
    void currentUser_isAdmin_returnsAdminPrivileges(Set<String> roles, boolean expected) {
        // Arrange
        CurrentUser currentUser = new CurrentUser("id-01", "bob", roles);

        // Act + Assert
        assertThat(currentUser.isAdmin()).isEqualTo(expected);
    }

    @Test
    void currentUser_roles_shouldNotMutateRolesSet() {
        // Arrange
        Set<String> source = new HashSet<>(Set.of("USER"));
        CurrentUser user = new CurrentUser("id-10", "bob", source);

        // Act
        source.add("ADMIN");

        // Assert
        assertThat(user.roles()).doesNotContain("ADMIN");
    }

    @Test
    void currentUser_roles_throwsUnsupportedOperationException() {
        // Arrange
        CurrentUser user = new CurrentUser("id-10", "bob", Set.of("USER"));

        // Act + Assert
        assertThatThrownBy(() -> user.roles().add("ADMIN")).isInstanceOf(UnsupportedOperationException.class);
    }
}
