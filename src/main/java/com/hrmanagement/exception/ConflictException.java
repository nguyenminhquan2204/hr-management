package com.hrmanagement.exception;

import java.io.Serial;

/** The request is valid, but clashes with the current state of the data (HTTP 409). */
public class ConflictException extends RuntimeException implements Localizable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String messageKey;
    private final transient Object[] messageArgs;

    /** Plain text message, not translated. Prefer the {@link LocalizedMessage} constructor. */
    public ConflictException(String message) {
        super(message);
        this.messageKey = null;
        this.messageArgs = new Object[0];
    }

    public ConflictException(LocalizedMessage message) {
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
