package com.hrmanagement.exception;

/**
 * A message key plus its arguments. The key is translated when the response is built,
 * using the language of the request (see ADR-006).
 */
public record LocalizedMessage(String key, Object... args) {

    public static LocalizedMessage of(String key, Object... args) {
        return new LocalizedMessage(key, args);
    }
}
