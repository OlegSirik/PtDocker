package ru.pt.api.dto.exception;

import ru.pt.api.dto.errors.ErrorModel;

public class ConflictException extends RuntimeException {
    private final ErrorModel errorModel;

    public ConflictException(ErrorModel errorModel) {
        super(errorModel.getMessage());
        this.errorModel = errorModel;
    }

    public ConflictException(String message) {
        super(message);
        this.errorModel = new ErrorModel(409, message);
    }

    public ErrorModel getErrorModel() {
        return errorModel;
    }
}
