package net.tfassbender.checklist.resource;

import io.vertx.ext.web.Router;
import io.vertx.ext.web.RoutingContext;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;

/**
 * Serves the frontend's start page for its own routes (/login, /list/...). They only exist in the browser, so
 * without this, reloading such a page or opening a link to it ends in a 404.
 */
@ApplicationScoped
public class FrontendRoutes {

    void init(@Observes Router router) {
        // before the REST endpoints and static files, which would answer with 404
        router.get().order(-1).handler(FrontendRoutes::handle);
    }

    private static void handle(RoutingContext context) {
        if (isFrontendRoute(context.normalizedPath())) {
            context.reroute("/");
        } else {
            context.next();
        }
    }

    /** Everything but the API, Quarkus' own pages (/q, dev mode) and files, which have an extension. */
    private static boolean isFrontendRoute(String path) {
        boolean isFile = path.substring(path.lastIndexOf('/') + 1).contains(".");
        return !path.equals("/") && !isFile && !isBelow(path, "/api") && !isBelow(path, "/q");
    }

    private static boolean isBelow(String path, String parent) {
        return path.equals(parent) || path.startsWith(parent + "/");
    }
}
