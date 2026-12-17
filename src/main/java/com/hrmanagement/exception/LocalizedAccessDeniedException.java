package com.hrmanagement.exception;

import java.io.Serial;

import org.springframework.security.access.AccessDeniedException;

/** Access denied by a business rule, with a translatable message (HTTP 403). */
public class LocalizedAccessDeniedException extends AccessDeniedException implements Localizable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String messageKey;
    private final transient Object[] messageArgs;

    public LocalizedAccessDeniedException(LocalizedMessage message) {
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
