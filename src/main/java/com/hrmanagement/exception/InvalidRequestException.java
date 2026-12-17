package com.hrmanagement.exception;

import java.io.Serial;

/** Thrown when a request is well-formed but breaks a business rule (maps to HTTP 400). */
public class InvalidRequestException extends RuntimeException implements Localizable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String messageKey;
    private final transient Object[] messageArgs;

    /** Plain text message, not translated. Prefer the {@link LocalizedMessage} constructor. */
    public InvalidRequestException(String message) {
        super(message);
        this.messageKey = null;
        this.messageArgs = new Object[0];
    }

    public InvalidRequestException(LocalizedMessage message) {
        super(message.key());
        this.messageKey = message.key();
        this.messageArgs = message.args();
    }

    @Override
    public String getMessageKey() {
        return messageKey;
    }

    @Override
    public Object[] getMessageArgs() {
        return messageArgs;
    }
}
