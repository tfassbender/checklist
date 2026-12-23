package net.tfassbender.checklist.resource;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.path.json.JsonPath;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

import static io.restassured.RestAssured.given;
import static net.tfassbender.checklist.resource.ApiTestClient.*;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class TokenLifecycleTest {

    private static final Duration WEB_LIFETIME = Duration.ofDays(30);
    private static final Duration APP_LIFETIME = Duration.ofDays(365);

    @Test
    void testTokenLifetimes() {
        String username = uniqueUsername();

        assertEquals(WEB_LIFETIME, lifetime(registerForToken(username, false)));
        assertEquals(APP_LIFETIME, lifetime(login(username, PASSWORD, true).path("token")));
        assertEquals(WEB_LIFETIME, lifetime(login(username, PASSWORD, false).path("token")));
    }

    @Test
    void testRefreshKeepsUserAndLifetime() {
        String username = uniqueUsername();
        String webToken = registerForToken(username, false);
        String appToken = login(username, PASSWORD, true).path("token");

        assertEquals(WEB_LIFETIME, lifetime(refresh(webToken, username)));
        assertEquals(APP_LIFETIME, lifetime(refresh(appToken, username)));
    }

    @Test
    void testRefreshedTokenWorks() {
        String username = uniqueUsername();
        String token = refresh(registerForToken(username, true), username);

        as(token).get("/api/lists").then().statusCode(200);
    }

    @Test
    void testRefreshWithoutToken() {
        given().post("/api/auth/refresh").then().statusCode(401);
    }

    @Test
    void testManipulatedTokenIsRejected() {
        String[] parts = registerForToken(uniqueUsername(), false).split("\\.");
        String otherUser = payload(parts[1]).replaceAll("User_[0-9a-f]+", uniqueUsername());
        String forged = parts[0] + "."
                + Base64.getUrlEncoder().withoutPadding().encodeToString(otherUser.getBytes(StandardCharsets.UTF_8))
                + "." + parts[2];

        as(forged).get("/api/lists").then().statusCode(401);
    }

    @Test
    void testLogoutAllRevokesAllTokensOfTheUser() {
        String username = uniqueUsername();
        String webToken = registerForToken(username, false);
        String appToken = login(username, PASSWORD, true).path("token");
        String otherUsersToken = registerForToken(uniqueUsername(), false);

        as(webToken).post("/api/auth/logout-all").then().statusCode(204);

        as(webToken).get("/api/lists").then().statusCode(401);
        as(appToken).get("/api/lists").then().statusCode(401);
        as(appToken).post("/api/auth/refresh").then().statusCode(401);
        as(otherUsersToken).get("/api/lists").then().statusCode(200);

        // logging in again works immediately
        String newToken = login(username, PASSWORD, false).path("token");
        as(newToken).get("/api/lists").then().statusCode(200);
    }

    private static String refresh(String token, String username) {
        return as(token).post("/api/auth/refresh")
                .then().statusCode(200)
                .body("username", equalTo(username))
                .extract().path("token");
    }

    private static Duration lifetime(String token) {
        JsonPath claims = JsonPath.from(payload(token.split("\\.")[1]));
        return Duration.ofSeconds(claims.getLong("exp") - claims.getLong("iat"));
    }

    private static String payload(String encoded) {
        return new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
    }
}
