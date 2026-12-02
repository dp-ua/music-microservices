package com.music.security;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.servlet.http.HttpServletResponse;

/**
 * 401 and 403 answers in the same JSON format as the other errors of the services:
 * {@code {"errorMessage": "...", "errorCode": "401"}}.
 */
public final class JsonErrorHandlers {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private JsonErrorHandlers() {
    }

    /** 401: no token, an expired or an invalid one. */
    public static AuthenticationEntryPoint unauthorized() {
        return (request, response, ex) -> write(response, HttpStatus.UNAUTHORIZED,
                "Authentication is required: a valid Bearer token is missing, expired or invalid");
    }

    /** 403: the token is valid, but the role does not allow the request. */
    public static AccessDeniedHandler forbidden() {
        return (request, response, ex) -> write(response, HttpStatus.FORBIDDEN,
                "Access denied: your role does not allow " + request.getMethod() + " " + request.getRequestURI());
    }

    private static void write(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("errorMessage", message);
        body.put("errorCode", String.valueOf(status.value()));
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        MAPPER.writeValue(response.getWriter(), body);
    }

}
