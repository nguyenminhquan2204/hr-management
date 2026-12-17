package com.hrmanagement.exception;

/** An exception that may carry a message key. Null key means a plain, untranslated message. */
public interface Localizable {

    /** Message key, or null when the exception holds a plain text message. */
    String getMessageKey();

    Object[] getMessageArgs();
}
