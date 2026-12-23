package net.tfassbender.checklist.resource;

import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import net.tfassbender.checklist.dto.VersionResponse;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Public: lets the Android app check that an address belongs to a checklist server. */
@Path("/api/version")
@Produces(MediaType.APPLICATION_JSON)
public class VersionResource {

    @ConfigProperty(name = "quarkus.application.name")
    String applicationName;

    @ConfigProperty(name = "quarkus.application.version")
    String applicationVersion;

    @GET
    public VersionResponse version() {
        return new VersionResponse(applicationName, applicationVersion);
    }
}
