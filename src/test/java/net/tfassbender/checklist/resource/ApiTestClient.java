package net.tfassbender.checklist.resource;

import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.Map;
import java.util.UUID;

import static io.restassured.RestAssured.given;

/** Shared requests of the API tests. */
final class ApiTestClient {

    static final String PASSWORD = "password123";

    private ApiTestClient() {
    }

    /** A new name for every test, so the tests don't need an empty data directory. */
    static String uniqueUsername() {
        return "User_" + UUID.randomUUID().toString().replace("-", "");
    }

    static Response register(String username, boolean longLived) {
        return post("/api/auth/register", username, PASSWORD, longLived);
    }

    static Response login(String username, String password, boolean longLived) {
        return post("/api/auth/login", username, password, longLived);
    }

    private static Response post(String path, String username, String password, boolean longLived) {
        return given()
                .contentType(ContentType.JSON)
                .body(Map.of("username", username, "password", password, "longLived", longLived))
                .post(path);
    }

    static String registerForToken(String username, boolean longLived) {
        return register(username, longLived).then().statusCode(200).extract().path("token");
    }

    static RequestSpecification as(String token) {
        return given().header("Authorization", "Bearer " + token);
    }

    static String createList(String token, String name) {
        return as(token).contentType(ContentType.JSON).body(Map.of("name", name))
                .post("/api/lists")
                .then().statusCode(201).extract().path("id");
    }

    static String addItem(String token, String listId, String description) {
        return as(token).contentType(ContentType.JSON).body(Map.of("description", description))
                .post("/api/lists/" + listId + "/items")
                .then().statusCode(201).extract().path("id");
    }
}
