package com.music.security.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import feign.RequestTemplate;

class ServiceTokenProviderTest {

    private static final String TOKEN_URI = "http://keycloak/token";

    private final MutableClock clock = new MutableClock();
    private MockRestServiceServer keycloak;
    private ServiceTokenProvider provider;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        keycloak = MockRestServiceServer.bindTo(builder).build();
        var properties = new ServiceClientProperties(TOKEN_URI, "resource-service", "secret", Duration.ofSeconds(30));
        provider = new ServiceTokenProvider(builder.build(), properties, clock);
    }

    @Test
    @DisplayName("Requests a token with the client credentials grant")
    void sendsClientCredentials() {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", "resource-service");
        form.add("client_secret", "secret");
        keycloak.expect(requestTo(TOKEN_URI))
                .andExpect(content().formData(form))
                .andRespond(withSuccess("{\"access_token\":\"t1\",\"expires_in\":300}", MediaType.APPLICATION_JSON));

        assertThat(provider.getToken()).isEqualTo("t1");
        keycloak.verify();
    }

    @Test
    @DisplayName("The token is cached until shortly before it expires, then renewed")
    void cachesAndRenews() {
        keycloak.expect(requestTo(TOKEN_URI))
                .andRespond(withSuccess("{\"access_token\":\"t1\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
        keycloak.expect(requestTo(TOKEN_URI))
                .andRespond(withSuccess("{\"access_token\":\"t2\",\"expires_in\":300}", MediaType.APPLICATION_JSON));

        assertThat(provider.getToken()).isEqualTo("t1");
        clock.plusSeconds(200);
        assertThat(provider.getToken()).isEqualTo("t1");
        clock.plusSeconds(71); // 271 s of 300: less than 30 s are left
        assertThat(provider.getToken()).isEqualTo("t2");
        keycloak.verify();
    }

    @Test
    @DisplayName("Keycloak error: IllegalStateException")
    void keycloakFailure() {
        keycloak.expect(requestTo(TOKEN_URI)).andRespond(withServerError());

        assertThatThrownBy(provider::getToken).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("The Feign interceptor adds the Bearer header")
    void interceptorAddsHeader() {
        keycloak.expect(requestTo(TOKEN_URI))
                .andRespond(withSuccess("{\"access_token\":\"t1\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
        var template = new RequestTemplate();

        new ServiceTokenFeignInterceptor(provider).apply(template);

        assertThat(template.headers().get("Authorization")).isEqualTo(List.of("Bearer t1"));
    }

    private static class MutableClock extends Clock {

        private Instant now = Instant.parse("2026-01-01T00:00:00Z");

        void plusSeconds(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }

    }

}
