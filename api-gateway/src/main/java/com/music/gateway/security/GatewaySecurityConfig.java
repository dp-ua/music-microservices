package com.music.gateway.security;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.server.ServerWebExchange;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.music.security.KeycloakRealmRoleConverter;
import com.music.security.Roles;

import reactor.core.publisher.Mono;

/**
 * Entry point of the system (Module 8): the gateway checks the JWT (signature, expiry, issuer) before a request is
 * routed to a service, so a request without a valid token never reaches the services (401).
 * The same role rules as in the services give an early 403: GET for ADMIN and USER, POST and DELETE for ADMIN only.
 * The token is passed on to the service in the Authorization header, the services check it again.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
public class GatewaySecurityConfig {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Bean
    SecurityWebFilterChain gatewaySecurityFilterChain(ServerHttpSecurity http) {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new KeycloakRealmRoleConverter());

        http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .authorizeExchange(auth -> auth
                        .pathMatchers("/actuator/health/**", "/actuator/info", "/actuator/prometheus").permitAll()
                        // routes and other management endpoints of the gateway itself
                        .pathMatchers("/actuator/**").hasRole(Roles.ADMIN)
                        .pathMatchers(HttpMethod.GET).hasAnyRole(Roles.ADMIN, Roles.USER)
                        .pathMatchers(HttpMethod.POST).hasRole(Roles.ADMIN)
                        .pathMatchers(HttpMethod.DELETE).hasRole(Roles.ADMIN)
                        .anyExchange().denyAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(unauthorized())
                        .accessDeniedHandler(forbidden()))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint(unauthorized())
                        .accessDeniedHandler(forbidden())
                        .jwt(j -> j.jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(converter))));
        return http.build();
    }

    private static ServerAuthenticationEntryPoint unauthorized() {
        return (exchange, ex) -> write(exchange, HttpStatus.UNAUTHORIZED,
                "Authentication is required: a valid Bearer token is missing, expired or invalid");
    }

    private static ServerAccessDeniedHandler forbidden() {
        return (exchange, ex) -> write(exchange, HttpStatus.FORBIDDEN,
                "Access denied: your role does not allow " + exchange.getRequest().getMethod() + " "
                        + exchange.getRequest().getPath().value());
    }

    /** Same JSON as the services: {"errorMessage": "...", "errorCode": "401"}. */
    private static Mono<Void> write(ServerWebExchange exchange, HttpStatus status, String message) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("errorMessage", message);
        body.put("errorCode", String.valueOf(status.value()));
        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        try {
            DataBuffer buffer = response.bufferFactory().wrap(MAPPER.writeValueAsBytes(body));
            return response.writeWith(Mono.just(buffer));
        } catch (Exception e) {
            return Mono.error(e);
        }
    }

}
