package com.music.security.client;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Gets an access token for the service itself (client credentials grant) and keeps it until shortly before it
 * expires, so Keycloak is called once per token lifetime and not on every request.
 */
public class ServiceTokenProvider {

    private final RestClient restClient;
    private final ServiceClientProperties properties;
    private final Clock clock;

    private String token;
    private Instant renewAt = Instant.MIN;

    public ServiceTokenProvider(RestClient restClient, ServiceClientProperties properties, Clock clock) {
        this.restClient = restClient;
        this.properties = properties;
        this.clock = clock;
    }

    /** A valid access token. Throws {@link IllegalStateException} when Keycloak does not give one. */
    public synchronized String getToken() {
        if (token == null || !clock.instant().isBefore(renewAt)) {
            fetch();
        }
        return token;
    }

    private void fetch() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());

        Map<?, ?> response;
        try {
            response = restClient.post()
                    .uri(properties.tokenUri())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(Map.class);
        } catch (RuntimeException e) {
            throw new IllegalStateException("Can not get a service token for client '" + properties.clientId() + "'", e);
        }
        if (response == null || !(response.get("access_token") instanceof String accessToken)) {
            throw new IllegalStateException("The token endpoint returned no access_token");
        }
        long expiresIn = response.get("expires_in") instanceof Number n ? n.longValue() : 60;
        this.token = accessToken;
        this.renewAt = clock.instant().plusSeconds(expiresIn).minus(properties.expiryMargin());
    }

}
