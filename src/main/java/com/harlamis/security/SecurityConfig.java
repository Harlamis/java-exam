package com.harlamis.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.authority.mapping.GrantedAuthoritiesMapper;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.oauth2.client.oidc.web.logout.OidcClientInitiatedLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/*
 * 📝 Для екзамену (Питання 3). Кожен HTTP-запит ДО контролера проходить через ланцюг фільтрів (SecurityFilterChain).
 * Ланцюгів може бути кілька: FilterChainProxy бере ПЕРШИЙ (за @Order), чий securityMatcher підходить.
 *   №1 REST API (/api/**): токен у заголовку, без сесії, без CSRF, без токена → 401.
 *   №2 Браузер (усе інше):  логін-форма, сесія через cookie, CSRF увімкнено, без логіну → 302 на /login.
 * Одного ланцюга недостатньо, бо вимоги протилежні.
 *
 * П'ять питань до кожного ланцюга:
 *   1) для яких запитів?            securityMatcher + @Order
 *   2) як користувач доводить, хто він?   oauth2ResourceServer / formLogin / oauth2Login
 *   3) хто куди має доступ?         authorizeHttpRequests (правила згори вниз, перше збіжне виграє, anyRequest останній)
 *   4) чи пам'ятаємо між запитами?  sessionManagement
 *   5) чи потрібен CSRF?            csrf (потрібен там, де сесія через cookie)
 */
@EnableMethodSecurity // вмикає @PreAuthorize / @PostAuthorize; без неї вони мовчки ігноруються
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // 📝 Питання 4: BearerTokenAuthenticationFilter дістає токен → JwtDecoder перевіряє підпис/exp/iss
    //   → наш конвертер робить Authentication з CurrentUser → SecurityContextHolder → @AuthenticationPrincipal.
    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(
            HttpSecurity http, RestAuthEntryPoint authEntryPoint, RestAccessDeniedHandler accessDeniedHandler)
            throws Exception {
        return http.securityMatcher("/api/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/public/**").permitAll()
                        .requestMatchers("/api/v1/admin/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable)
                // JSON-відповіді 401/403 задаються у двох місцях, бо помилку можуть виявити два різні фільтри:
                //   oauth2ResourceServer — токен є, але невалідний (BearerTokenAuthenticationFilter);
                //   exceptionHandling    — токена немає або бракує прав (ExceptionTranslationFilter).
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakJwtAuthenticationConverter()))
                        .authenticationEntryPoint(authEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint(authEntryPoint)
                        .accessDeniedHandler(accessDeniedHandler))
                .build();
    }

    // 📝 Без securityMatcher ланцюг ловить усе, тому він другий. Сесія і CSRF тут лишаються за замовчуванням.
    @Bean
    @Order(2)
    public SecurityFilterChain webSecurityFilterChain(
            HttpSecurity http, ClientRegistrationRepository clientRegistrationRepository) throws Exception {
        OidcClientInitiatedLogoutSuccessHandler logoutSuccessHandler =
                new OidcClientInitiatedLogoutSuccessHandler(clientRegistrationRepository);
        logoutSuccessHandler.setPostLogoutRedirectUri("{baseUrl}/");
        return http.authorizeHttpRequests(auth -> auth.requestMatchers("/", "/public/**", "/error")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .formLogin(Customizer.withDefaults())
                .oauth2Login(oauth2 -> oauth2.userInfoEndpoint(
                        userInfo -> userInfo.userAuthoritiesMapper(keycloakAuthoritiesMapper())))
                .logout(logout -> logout.logoutSuccessHandler(logoutSuccessHandler))
                .build();
    }

    // 📝 Spring Boot не створює тестового користувача "user", коли на classpath є OAuth2, тому для форми він заданий
    // явно.
    @Bean
    public UserDetailsService userDetailsService() {
        UserDetails userDetails = User.withUsername("web")
                .password("{noop}web") // {noop} just for tutorial
                .roles("USER")
                .build();
        return new InMemoryUserDetailsManager(userDetails);
    }

    private GrantedAuthoritiesMapper keycloakAuthoritiesMapper() {
        return authorities -> {
            Set<GrantedAuthority> mapped = new HashSet<>(authorities);
            for (GrantedAuthority authority : authorities) {
                if (authority instanceof OidcUserAuthority oidcAuthority) {
                    Map<String, Object> realmAccess = oidcAuthority.getIdToken().getClaimAsMap("realm_access");
                    KeycloakRoles.fromRealmAccess(realmAccess)
                            .forEach(role -> mapped.add(new SimpleGrantedAuthority("ROLE_" + role)));
                }
            }
            return mapped;
        };
    }
}
