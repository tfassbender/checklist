package net.tfassbender.checklist.error;

import jakarta.ws.rs.core.Response.Status;

/**
 * The errors a client can receive. The web frontend and the Android app translate them by name,
 * so renaming a code breaks the translations.
 */
public enum ErrorCode {
    USERNAME_REQUIRED(Status.BAD_REQUEST),
    USERNAME_INVALID(Status.BAD_REQUEST),
    USERNAME_EXISTS(Status.BAD_REQUEST),
    PASSWORD_TOO_SHORT(Status.BAD_REQUEST),
    INVALID_CREDENTIALS(Status.UNAUTHORIZED),
    REGISTRATION_CLOSED(Status.FORBIDDEN),
    TOO_MANY_ATTEMPTS(Status.TOO_MANY_REQUESTS),
    LIST_NOT_FOUND(Status.NOT_FOUND),
    LIST_NAME_REQUIRED(Status.BAD_REQUEST),
    LIST_NAME_EXISTS(Status.CONFLICT),
    ITEM_NOT_FOUND(Status.NOT_FOUND),
    ITEM_DESCRIPTION_REQUIRED(Status.BAD_REQUEST),
    STORAGE_FAILED(Status.INTERNAL_SERVER_ERROR);

    private final Status status;

    ErrorCode(Status status) {
        this.status = status;
    }

    public int httpStatus() {
        return status.getStatusCode();
    }
}
