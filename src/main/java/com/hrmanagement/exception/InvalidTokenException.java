package com.hrmanagement.exception;

import java.io.Serial;

public class InvalidTokenException extends RuntimeException implements Localizable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String messageKey;
    private final transient Object[] messageArgs;

    /** Plain text message, not translated. Prefer the {@link LocalizedMessage} constructor. */
    public InvalidTokenException(String message) {
        super(message);
        this.messageKey = null;
        this.messageArgs = new Object[0];
    }

    public InvalidTokenException(LocalizedMessage message) {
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
