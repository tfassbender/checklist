package net.tfassbender.checklist.resource;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static net.tfassbender.checklist.resource.ApiTestClient.*;
import static org.hamcrest.CoreMatchers.equalTo;

@QuarkusTest
@TestProfile(RegistrationClosedTest.ClosedRegistration.class)
class RegistrationClosedTest {

    public static class ClosedRegistration implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of("checklist.registration.enabled", "false");
        }
    }

    @Test
    void testRegisterIsRejected() {
        register(uniqueUsername(), false).then()
                .statusCode(403).body("code", equalTo("REGISTRATION_CLOSED"));
    }
}
