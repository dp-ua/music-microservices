package com.music.e2e;

import java.util.HashMap;
import java.util.Map;

import io.restassured.RestAssured;

/**
 * Access tokens of the demo users of the Keycloak realm "music" (password grant of the public client music-api).
 * The token of a user is requested once per run and reused.
 */
final class E2eTokens {

    private static final Map<String, String> CACHE = new HashMap<>();

    private E2eTokens() {
    }

    static String keycloakUrl() {
        return System.getProperty("e2e.keycloakUrl", "http://localhost:8180");
    }

    /** The demo users have the password equal to the user name: admin/admin (ADMIN), user/user (USER). */
    static synchronized String tokenOf(String username) {
        return CACHE.computeIfAbsent(username, E2eTokens::request);
    }

    private static String request(String username) {
        var response = RestAssured.given()
                .formParam("grant_type", "password")
                .formParam("client_id", "music-api")
                .formParam("username", username)
                .formParam("password", username)
                .post(keycloakUrl() + "/realms/music/protocol/openid-connect/token");
        if (response.statusCode() != 200) {
            throw new IllegalStateException("Keycloak did not give a token for '" + username + "' (status "
                    + response.statusCode() + ") at " + keycloakUrl() + ". Is the stack started?");
        }
        return response.jsonPath().getString("access_token");
    }

}
