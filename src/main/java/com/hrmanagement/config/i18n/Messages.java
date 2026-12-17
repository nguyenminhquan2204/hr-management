package com.hrmanagement.config.i18n;

import java.util.Locale;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.LocaleResolver;

import com.hrmanagement.exception.Localizable;
import com.hrmanagement.exception.LocalizedMessage;

import jakarta.servlet.http.HttpServletRequest;

/** Translates message keys using the language of the current request. */
@Component
public class Messages {

    private final MessageSource messageSource;
    private final LocaleResolver localeResolver;

    public Messages(MessageSource messageSource, LocaleResolver localeResolver) {
        this.messageSource = messageSource;
        this.localeResolver = localeResolver;
    }

    /** Use inside controllers, services and exception handlers (locale is set by DispatcherServlet). */
    public String get(String key, Object... args) {
        return resolve(key, LocaleContextHolder.getLocale(), args);
    }

    public String get(LocalizedMessage message) {
        return get(message.key(), message.args());
    }

    /** Use in servlet filters and security handlers, which run before DispatcherServlet. */
    public String get(HttpServletRequest request, String key, Object... args) {
        return resolve(key, localeResolver.resolveLocale(request), args);
    }

    /** Message of an exception: translated when it holds a key, otherwise its plain text. */
    public String of(RuntimeException ex) {
        if (ex instanceof Localizable localizable && localizable.getMessageKey() != null) {
            return get(localizable.getMessageKey(), localizable.getMessageArgs());
        }
        return ex.getMessage();
    }

    /** Name of a resource such as "User" (key resource.user). Falls back to the raw name. */
    public String resourceName(String name) {
        return lookup("resource." + normalize(name), name);
    }

    /** Name of a field such as "email" (key field.email). Falls back to the raw name. */
    public String fieldName(String name) {
        return lookup("field." + normalize(name), name);
    }

    private String lookup(String key, String fallback) {
        return messageSource.getMessage(key, null, fallback, LocaleContextHolder.getLocale());
    }

    // "Leave request" -> "leave-request", "apiPath + method" -> "apipath-method"
    private static String normalize(String name) {
        return name.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-|-$", "");
    }

    // A missing key returns the key itself, so a gap is easy to see
    private String resolve(String key, Locale locale, Object... args) {
        return messageSource.getMessage(key, args, key, locale);
    }
}
