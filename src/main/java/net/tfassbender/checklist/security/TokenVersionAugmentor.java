package net.tfassbender.checklist.security;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.smallrye.mutiny.Uni;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import net.tfassbender.checklist.model.User;
import net.tfassbender.checklist.service.FileStorageService;
import org.eclipse.microprofile.jwt.JsonWebToken;

/**
 * Rejects tokens from before the user's last "log out on all devices". The signature alone can't tell,
 * so this looks up the user on every authenticated request.
 */
@ApplicationScoped
public class TokenVersionAugmentor implements SecurityIdentityAugmentor {

    @Inject
    FileStorageService storageService;

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (identity.isAnonymous() || !(identity.getPrincipal() instanceof JsonWebToken token)) {
            return Uni.createFrom().item(identity);
        }
        // reading the user file must not block the event loop
        return context.runBlocking(() -> {
            if (!isCurrent(token)) {
                throw new AuthenticationFailedException("The token was revoked");
            }
            return identity;
        });
    }

    private boolean isCurrent(JsonWebToken token) {
        Object tokenVersion = token.getClaim(JwtService.CLAIM_TOKEN_VERSION);
        return storageService.loadUser(token.getName())
                .map(User::getTokenVersion)
                .filter(currentVersion -> String.valueOf(currentVersion).equals(String.valueOf(tokenVersion)))
                .isPresent();
    }
}
