package com.music.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import io.cucumber.java.After;
import io.cucumber.java.Before;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;
import io.cucumber.java.en.When;
import io.restassured.RestAssured;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

/**
 * Steps of security.feature (Module 8): who may call what. The other features run as ADMIN
 * (see {@link MusicLibrarySteps#prepare()}), here the token is chosen in every request.
 */
public class SecuritySteps {

    private static final byte[] SOME_BYTES = {1, 2, 3};
    private static final String SONG_JSON =
            "{\"id\":999999999,\"name\":\"n\",\"artist\":\"a\",\"album\":\"al\",\"duration\":\"00:01\",\"year\":\"2020\"}";

    private final List<Long> createdResources = new ArrayList<>();
    private Response lastResponse;
    private Long resourceId;

    @Before
    public void prepare() {
        RestAssured.baseURI = E2eConfig.baseUrl();
        RestAssured.authentication = RestAssured.oauth2(E2eTokens.tokenOf("admin"));
        StackReadiness.awaitStack();
    }

    @After
    public void cleanUp() {
        if (!createdResources.isEmpty()) {
            var ids = String.join(",", createdResources.stream().map(String::valueOf).toList());
            RestAssured.given().auth().oauth2(E2eTokens.tokenOf("admin")).queryParam("id", ids).delete("/resources");
        }
    }

    @Given("an MP3 uploaded by the user {string}")
    public void anMp3UploadedBy(String username) throws Exception {
        byte[] file = SecuritySteps.class.getClassLoader().getResourceAsStream("valid-sample-with-required-tags.mp3")
                .readAllBytes();
        var response = as(username).contentType("audio/mpeg").body(file).post("/resources");
        assertThat(response.statusCode()).isEqualTo(200);
        resourceId = response.jsonPath().getLong("id");
        createdResources.add(resourceId);
    }

    @When("I send {string} {string} without a token")
    public void withoutToken(String method, String path) {
        lastResponse = send(RestAssured.given().auth().none(), method, path);
    }

    @When("I send {string} {string} with an invalid token")
    public void withInvalidToken(String method, String path) {
        lastResponse = send(RestAssured.given().auth().none().header("Authorization", "Bearer not-a-jwt"), method, path);
    }

    @When("the user {string} sends {string} {string}")
    public void asUser(String username, String method, String path) {
        lastResponse = send(as(username), method, path);
    }

    @When("the user {string} deletes this resource")
    public void deletesThisResource(String username) {
        lastResponse = as(username).queryParam("id", resourceId).delete("/resources");
    }

    @Then("the API answers {int}")
    public void theApiAnswers(int status) {
        assertThat(lastResponse.statusCode()).as(lastResponse.asString()).isEqualTo(status);
    }

    @Then("the error body has the code {string}")
    public void theErrorBodyHasTheCode(String code) {
        assertThat(lastResponse.jsonPath().getString("errorCode")).isEqualTo(code);
        assertThat(lastResponse.jsonPath().getString("errorMessage")).isNotBlank();
    }

    @Then("the user {string} can still download this resource")
    public void canStillDownload(String username) {
        var response = as(username).accept("audio/mpeg").get("/resources/" + resourceId);
        assertThat(response.statusCode()).isEqualTo(200);
    }

    private static RequestSpecification as(String username) {
        return RestAssured.given().auth().oauth2(E2eTokens.tokenOf(username));
    }

    private static Response send(RequestSpecification request, String method, String path) {
        return switch (method) {
            case "GET" -> request.get(path);
            case "POST" -> path.startsWith("/songs")
                    ? request.contentType("application/json").body(SONG_JSON).post(path)
                    : request.contentType("audio/mpeg").body(SOME_BYTES).post(path);
            case "DELETE" -> request.delete(path);
            default -> throw new IllegalArgumentException("Unsupported method " + method);
        };
    }

}
