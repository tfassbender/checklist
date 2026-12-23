package net.tfassbender.checklist.error;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import net.tfassbender.checklist.dto.ErrorResponse;
import org.jboss.logging.Logger;

@Provider
public class ApiExceptionMapper implements ExceptionMapper<ApiException> {

    private static final Logger LOG = Logger.getLogger(ApiExceptionMapper.class);

    @Override
    public Response toResponse(ApiException e) {
        int status = e.getCode().httpStatus();
        if (status >= 500) {
            LOG.error(e.getMessage(), e);
        }
        return Response.status(status)
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErrorResponse(e.getMessage(), status, e.getCode()))
                .build();
    }
}
