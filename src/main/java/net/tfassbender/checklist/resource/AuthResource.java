package net.tfassbender.checklist.resource;

import io.vertx.core.http.HttpServerRequest;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import net.tfassbender.checklist.dto.AuthResponse;
import net.tfassbender.checklist.dto.LoginRequest;
import net.tfassbender.checklist.dto.RegisterRequest;
import net.tfassbender.checklist.security.JwtService;
import net.tfassbender.checklist.service.AuthService;
import org.eclipse.microprofile.jwt.JsonWebToken;

@Path("/api/auth")
@Produces(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    AuthService authService;

    @Inject
    JsonWebToken token;

    @Context
    HttpServerRequest httpRequest;

    @POST
    @Path("/register")
    @Consumes(MediaType.APPLICATION_JSON)
    public AuthResponse register(RegisterRequest request) {
        return authService.register(request.username(), request.password(), request.longLived(), clientIp());
    }

    @POST
    @Path("/login")
    @Consumes(MediaType.APPLICATION_JSON)
    public AuthResponse login(LoginRequest request) {
        return authService.login(request.username(), request.password(), request.longLived(), clientIp());
    }

    /** Renews the token of this request, so clients that are used regularly never have to log in again. */
    @POST
    @Path("/refresh")
    @RolesAllowed("user")
    public AuthResponse refresh() {
        int tokenVersion = Integer.parseInt(claim(JwtService.CLAIM_TOKEN_VERSION));
        boolean longLived = Boolean.parseBoolean(claim(JwtService.CLAIM_LONG_LIVED));
        return authService.renew(token.getName(), tokenVersion, longLived);
    }

    @POST
    @Path("/logout-all")
    @RolesAllowed("user")
    public void logoutAll() {
        authService.logoutAll(token.getName());
    }

    /** Custom claims are JSON values (JsonNumber, JsonValue.TRUE), their text is the plain value. */
    private String claim(String name) {
        return String.valueOf(token.<Object>getClaim(name));
    }

    private String clientIp() {
        return httpRequest.remoteAddress().hostAddress();
    }
}
