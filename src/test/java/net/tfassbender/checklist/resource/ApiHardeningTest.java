package net.tfassbender.checklist.resource;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static io.restassured.RestAssured.given;
import static net.tfassbender.checklist.resource.ApiTestClient.*;
import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;

@QuarkusTest
class ApiHardeningTest {

    @Test
    void testParallelItemUpdatesAreAllKept() throws Exception {
        String token = registerForToken(uniqueUsername(), false);
        String listId = createList(token, "Parallel");
        int itemCount = 20;
        List<String> itemIds = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            itemIds.add(addItem(token, listId, "Item " + i));
        }

        try (ExecutorService executor = Executors.newFixedThreadPool(itemCount)) {
            List<Future<Integer>> results = itemIds.stream()
                    .map(itemId -> executor.submit(() -> checkItem(token, listId, itemId)))
                    .toList();
            for (Future<Integer> result : results) {
                assertEquals(200, result.get());
            }
        }

        as(token).get("/api/lists/" + listId).then()
                .body("items", hasSize(itemCount))
                .body("items.checked", everyItem(is(true)));
    }

    private static int checkItem(String token, String listId, String itemId) {
        return as(token).contentType(ContentType.JSON).body(Map.of("checked", true))
                .put("/api/lists/" + listId + "/items/" + itemId)
                .statusCode();
    }

    @Test
    void testListIdCanNotLeaveTheUsersDirectory() {
        String victim = uniqueUsername();
        String listId = createList(registerForToken(victim, false), "Private");
        String attackerToken = registerForToken(uniqueUsername(), false);

        for (String separator : List.of("%2F", "%5C")) {
            String path = String.join(separator, "..", "..", victim.toLowerCase(), "lists", listId);
            as(attackerToken).urlEncodingEnabled(false).get("/api/lists/" + path).then().statusCode(404);
            as(attackerToken).urlEncodingEnabled(false).delete("/api/lists/" + path).then().statusCode(404);
        }
    }

    @Test
    void testErrorCodes() {
        String username = uniqueUsername();
        String token = registerForToken(username, false);
        createList(token, "Groceries");

        register(username, false).then().statusCode(400).body("code", equalTo("USERNAME_EXISTS"));
        login(username, "wrong password", false).then().statusCode(401).body("code", equalTo("INVALID_CREDENTIALS"));
        as(token).contentType(ContentType.JSON).body(Map.of("name", "groceries")).post("/api/lists")
                .then().statusCode(409).body("code", equalTo("LIST_NAME_EXISTS"));
        as(token).get("/api/lists/unknown")
                .then().statusCode(404).body("code", equalTo("LIST_NOT_FOUND"));
    }

    @Test
    void testLoginIsBlockedAfterTooManyFailures() {
        String username = uniqueUsername();
        String token = registerForToken(username, false);
        for (int i = 0; i < 10; i++) {
            login(username, "wrong password", false).then().statusCode(401);
        }

        // also with the right password and another case, but the running session stays usable
        login(username.toUpperCase(), PASSWORD, false).then()
                .statusCode(429).body("code", equalTo("TOO_MANY_ATTEMPTS"));
        as(token).get("/api/lists").then().statusCode(200);
    }

    @Test
    void testVersionIsPublic() {
        given().get("/api/version").then()
                .statusCode(200)
                .body("application", equalTo("checklist"))
                .body("version", notNullValue());
    }
}
