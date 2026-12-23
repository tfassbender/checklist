package net.tfassbender.checklist.security;

import io.quarkus.runtime.StartupEvent;
import io.smallrye.jwt.build.Jwt;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Set;

@ApplicationScoped
public class JwtService {

    /** The user's token version when the token was created, see {@link TokenVersionAugmentor}. */
    public static final String CLAIM_TOKEN_VERSION = "token_version";
    /** Whether a renewed token is long-lived again. */
    public static final String CLAIM_LONG_LIVED = "long_lived";

    private static final int MIN_SECRET_BYTES = 32;

    @ConfigProperty(name = "jwt.expiration.hours", defaultValue = "720")
    int expirationHours;

    @ConfigProperty(name = "jwt.expiration.long-lived.hours", defaultValue = "8760")
    int longLivedExpirationHours;

    @ConfigProperty(name = "mp.jwt.verify.issuer", defaultValue = "checklist-app")
    String issuer;

    @ConfigProperty(name = "checklist.jwt.secret")
    String secret;

    private SecretKey secretKey;

    /** At startup, so that a bad secret is noticed immediately and not at the first login. */
    void init(@Observes StartupEvent event) {
        byte[] secretBytes = decodeSecret();
        if (secretBytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("checklist.jwt.secret must have at least " + MIN_SECRET_BYTES + " bytes");
        }
        secretKey = new SecretKeySpec(secretBytes, "HmacSHA256");
    }

    /** Accepts both base64 alphabets, like the verification key (a JWK) in application.properties. */
    private byte[] decodeSecret() {
        try {
            return Base64.getUrlDecoder().decode(secret.replace('+', '-').replace('/', '_'));
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("checklist.jwt.secret is not valid base64", e);
        }
    }

    public String generateToken(String username, int tokenVersion, boolean longLived) {
        Instant now = Instant.now();
        Duration lifetime = Duration.ofHours(longLived ? longLivedExpirationHours : expirationHours);

        return Jwt.issuer(issuer)
                .upn(username)
                .subject(username)
                .groups(Set.of("user"))
                .claim(CLAIM_TOKEN_VERSION, tokenVersion)
                .claim(CLAIM_LONG_LIVED, longLived)
                .issuedAt(now)
                .expiresAt(now.plus(lifetime))
                .sign(secretKey);
    }
}
