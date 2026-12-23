package net.tfassbender.checklist.resource;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static io.restassured.RestAssured.given;
import static net.tfassbender.checklist.resource.ApiTestClient.*;

@QuarkusTest
@TestProfile(RegistrationLimitsTest.StrictLimits.class)
class RegistrationLimitsTest {

    public static class StrictLimits implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("checklist.rate-limit.registrations-per-ip", "2");
        }
    }

    @Test
    void testRegistrationsAreLimitedPerForwardedAddress() {
        registerFrom("203.0.113.1", 200);
        registerFrom("203.0.113.1", 200);
        registerFrom("203.0.113.1", 429);
        // another client behind the same proxy isn't affected
        registerFrom("203.0.113.2", 200);
    }

    private static void registerFrom(String address, int expectedStatus) {
        given().header("X-Forwarded-For", address)
                .contentType("application/json")
                .body(Map.of("username", uniqueUsername(), "password", PASSWORD))
                .post("/api/auth/register")
                .then().statusCode(expectedStatus);
    }
}
