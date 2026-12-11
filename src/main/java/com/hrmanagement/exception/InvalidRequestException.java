package com.hrmanagement.exception;

import java.io.Serial;

/** Thrown when a request is well-formed but breaks a business rule (maps to HTTP 400). */
public class InvalidRequestException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public InvalidRequestException(String message) {
        super(message);
    }
}
