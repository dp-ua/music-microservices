package com.music.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

/**
 * The access rules of the API with real signed JWTs: the whole chain (decoder, role converter, rules, JSON errors).
 * The tokens are signed with a test key, in the environment they come from Keycloak.
 */
@WebMvcTest(ResourceServerSecurityTest.DemoController.class)
class ResourceServerSecurityTest {

    private static final String SECRET = "0123456789-0123456789-0123456789-0123456789";
    private static final SecretKey KEY = new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256");

    @SpringBootConfiguration
    @Import({DemoController.class, ResourceServerSecurityConfig.class})
    static class WebLayerConfiguration {

        @Bean
        JwtDecoder jwtDecoder() {
            return NimbusJwtDecoder.withSecretKey(KEY).macAlgorithm(MacAlgorithm.HS256).build();
        }

    }

    @RestController
    static class DemoController {

        @GetMapping("/items")
        String list() {
            return "ok";
        }

        @PostMapping("/items")
        String create() {
            return "ok";
        }

        @DeleteMapping("/items")
        String remove() {
            return "ok";
        }

        @PutMapping("/items")
        String update() {
            return "ok";
        }

    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("ADMIN: GET, POST and DELETE are allowed")
    void adminCanDoEverything() throws Exception {
        String token = token("ADMIN");
        mockMvc.perform(authorized(get("/items"), token)).andExpect(status().isOk());
        mockMvc.perform(authorized(post("/items"), token)).andExpect(status().isOk());
        mockMvc.perform(authorized(delete("/items"), token)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("USER: GET is allowed, POST and DELETE give 403")
    void userCanOnlyRead() throws Exception {
        String token = token("USER");
        mockMvc.perform(authorized(get("/items"), token)).andExpect(status().isOk());
        mockMvc.perform(authorized(post("/items"), token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("403"));
        mockMvc.perform(authorized(delete("/items"), token)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A method that is not part of the API (PUT) is denied even for ADMIN")
    void otherMethodsAreDenied() throws Exception {
        mockMvc.perform(authorized(put("/items"), token("ADMIN"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("A token without a known role gives 403")
    void tokenWithoutRoles() throws Exception {
        mockMvc.perform(authorized(get("/items"), token())).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("No token: 401 in the JSON error format")
    void noToken() throws Exception {
        mockMvc.perform(get("/items"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("401"))
                .andExpect(jsonPath("$.errorMessage").exists());
        mockMvc.perform(post("/items")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("A garbage token: 401")
    void invalidToken() throws Exception {
        mockMvc.perform(authorized(get("/items"), "not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("401"));
    }

    @Test
    @DisplayName("A token with a wrong signature: 401")
    void wrongSignature() throws Exception {
        String forged = sign("another-secret-another-secret-another-secret", Instant.now().plusSeconds(300), "ADMIN");
        mockMvc.perform(authorized(get("/items"), forged)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("An expired token: 401")
    void expiredToken() throws Exception {
        String expired = sign(SECRET, Instant.now().minusSeconds(3600), "ADMIN");
        mockMvc.perform(authorized(get("/items"), expired)).andExpect(status().isUnauthorized());
    }

    private static MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private static String token(String... roles) throws Exception {
        return sign(SECRET, Instant.now().plusSeconds(300), roles);
    }

    private static String sign(String secret, Instant expiresAt, String... roles) throws Exception {
        var claims = new JWTClaimsSet.Builder()
                .subject("tester")
                .issueTime(new Date())
                .expirationTime(Date.from(expiresAt))
                .claim("realm_access", Map.of("roles", List.of(roles)))
                .build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }

}
