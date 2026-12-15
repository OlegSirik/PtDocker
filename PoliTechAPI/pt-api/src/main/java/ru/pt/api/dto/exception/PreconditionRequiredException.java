package ru.pt.api.dto.exception;

import ru.pt.api.dto.errors.ErrorModel;

/** RFC 6585: If-Match required → HTTP 428. */
public class PreconditionRequiredException extends RuntimeException {
    private final ErrorModel errorModel;

    public PreconditionRequiredException(String message) {
        super(message);
        this.errorModel = new ErrorModel(428, message);
    }

    public ErrorModel getErrorModel() {
        return errorModel;
    }
}
