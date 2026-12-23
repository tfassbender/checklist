package net.tfassbender.checklist.resource;

import io.quarkus.test.junit.QuarkusTest;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;

@QuarkusTest
class FrontendRoutesTest {

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login", "/list/7d9f3c1e-0000-4000-8000-000000000000", "/unknown"})
    void testPagesOfTheFrontendDeliverTheStartPage(String path) {
        given().get(path).then()
                .statusCode(200)
                .contentType("text/html")
                .body(containsString("<div id=\"root\">"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/unknown", "/assets/missing.js"})
    void testMissingEndpointsAndFilesAreStillNotFound(String path) {
        given().get(path).then().statusCode(404);
    }
}
