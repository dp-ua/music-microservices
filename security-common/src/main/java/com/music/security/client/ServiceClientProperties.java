package com.music.security.client;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Credentials of a service that calls other services (OAuth2 client credentials grant).
 * Setting {@code client-id} switches the service-to-service token on.
 *
 * @param tokenUri     token endpoint of Keycloak, as seen from the service (inside Docker: http://keycloak:8080/...)
 * @param clientId     client of the realm "music" whose service account has the role ADMIN
 * @param clientSecret secret of the client
 * @param expiryMargin the token is renewed this long before it expires
 */
@ConfigurationProperties(prefix = "security.service-client")
public record ServiceClientProperties(String tokenUri, String clientId, String clientSecret, Duration expiryMargin) {

    public ServiceClientProperties {
        if (expiryMargin == null) {
            expiryMargin = Duration.ofSeconds(30);
        }
    }

}
