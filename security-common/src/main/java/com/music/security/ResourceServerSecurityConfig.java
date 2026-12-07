package com.music.security;

import static org.springframework.security.config.Customizer.withDefaults;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Rules of the API (Module 8):
 * <ul>
 *   <li>GET: roles ADMIN and USER</li>
 *   <li>POST, DELETE: role ADMIN only</li>
 *   <li>everything else: denied</li>
 *   <li>health, metrics and API docs: open (Docker health check, Prometheus, Swagger)</li>
 * </ul>
 * No token or a bad one: 401. A valid token with a wrong role: 403.
 * The token is validated (signature, expiry, issuer) by the {@code JwtDecoder} that Spring Boot builds from
 * {@code spring.security.oauth2.resourceserver.jwt.*}.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
public class ResourceServerSecurityConfig {

    @Bean
    SecurityFilterChain resourceServerFilterChain(HttpSecurity http, JwtAuthenticationConverter jwtConverter)
            throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .cors(withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/**").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.GET).hasAnyRole(Roles.ADMIN, Roles.USER)
                        .requestMatchers(HttpMethod.POST).hasRole(Roles.ADMIN)
                        .requestMatchers(HttpMethod.DELETE).hasRole(Roles.ADMIN)
                        .anyRequest().denyAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(JsonErrorHandlers.unauthorized())
                        .accessDeniedHandler(JsonErrorHandlers.forbidden()))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint(JsonErrorHandlers.unauthorized())
                        .accessDeniedHandler(JsonErrorHandlers.forbidden())
                        .jwt(j -> j.jwtAuthenticationConverter(jwtConverter)));
        return http.build();
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRealmRoleConverter());
        return converter;
    }

}
