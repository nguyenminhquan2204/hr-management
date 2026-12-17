package com.hrmanagement.exception;

public class FileUploadException extends RuntimeException implements Localizable {

    private static final long serialVersionUID = 1L;

    private final String messageKey;
    private final transient Object[] messageArgs;

    /** Plain text message, not translated. Prefer the {@link LocalizedMessage} constructor. */
    public FileUploadException(String message) {
        super(message);
        this.messageKey = null;
        this.messageArgs = new Object[0];
    }

    public FileUploadException(LocalizedMessage message) {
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
