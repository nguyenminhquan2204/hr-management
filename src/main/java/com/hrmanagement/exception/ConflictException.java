package com.hrmanagement.exception;

import java.io.Serial;

/** The request is valid, but clashes with the current state of the data (HTTP 409). */
public class ConflictException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public ConflictException(String message) {
        super(message);
    }
}
