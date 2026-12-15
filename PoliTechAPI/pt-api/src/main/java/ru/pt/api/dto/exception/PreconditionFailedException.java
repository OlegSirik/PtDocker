package ru.pt.api.dto.exception;

import ru.pt.api.dto.errors.ErrorModel;

/** RFC 9110 If-Match failed → HTTP 412. */
public class PreconditionFailedException extends RuntimeException {
    private final ErrorModel errorModel;

    public PreconditionFailedException(String message) {
        super(message);
        this.errorModel = new ErrorModel(412, message);
    }

    public ErrorModel getErrorModel() {
        return errorModel;
    }
}
