package net.tfassbender.checklist.resource;

import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.lessThan;

/**
 * A trusted proxy that isn't recognized as an IP address is looked up in the DNS on every request. On a server whose
 * DNS doesn't answer, every request then took 5 seconds.
 */
@QuarkusTest
@TestProfile(ProxyDnsLookupTest.NoDnsProfile.class)
class ProxyDnsLookupTest {

    public static class NoDnsProfile implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            Map<String, String> config = new HashMap<>();
            // an address for documentation (RFC 5737), nothing answers there
            config.put("quarkus.vertx.resolver.servers", "192.0.2.1");
            // the tests' application.properties replaces the real one, but this is about the real proxy settings
            Properties real = new Properties();
            try (Reader reader = Files.newBufferedReader(Path.of("src/main/resources/application.properties"))) {
                real.load(reader);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
            real.stringPropertyNames().stream()
                    .filter(name -> name.startsWith("quarkus.http.proxy."))
                    .forEach(name -> config.put(name, real.getProperty(name)));
            return config;
        }
    }

    @Test
    void testRequestsDontWaitForTheDns() {
        given()
                .when().get("/api/version")
                .then().statusCode(200)
                .time(lessThan(3000L));
    }
}
