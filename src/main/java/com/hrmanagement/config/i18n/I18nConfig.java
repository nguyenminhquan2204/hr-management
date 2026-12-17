package com.hrmanagement.config.i18n;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.validation.Validator;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.AcceptHeaderLocaleResolver;

/**
 * Multi-language setup (ADR-006). It has 3 parts, and each part answers one question:
 * <ol>
 *   <li>{@link #messageSource()}: WHERE are the texts? (messages*.properties)</li>
 *   <li>{@link #localeResolver()}: WHICH language does this request want? (Accept-Language header)</li>
 *   <li>{@link #getValidator()}: how do DTO validation messages (@NotBlank ...) use the same texts?</li>
 * </ol>
 */
@Configuration
public class I18nConfig implements WebMvcConfigurer {

    // Used when the request has no Accept-Language header, or asks for a language we do not have
    public static final Locale DEFAULT_LOCALE = Locale.ENGLISH;

    // To add a language: add its Locale here AND create messages_xx.properties
    public static final List<Locale> SUPPORTED_LOCALES = List.of(Locale.ENGLISH, Locale.of("vi"));

    /**
     * Part 1: where the texts are.
     * "messages" means the files messages.properties (English, the base file) and
     * messages_vi.properties (Vietnamese) in src/main/resources.
     * Lookup for language vi: messages_vi.properties first, then messages.properties.
     */
    @Bean
    public MessageSource messageSource() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        // File name without language suffix and without ".properties"
        source.setBasename("messages");
        // Read files as UTF-8, so Vietnamese letters are not broken
        source.setDefaultEncoding(StandardCharsets.UTF_8.name());
        // Without this, an unknown language would use the server language instead of English
        source.setFallbackToSystemLocale(false);
        return source;
    }

    /**
     * Part 2: which language. It reads the Accept-Language header of each request.
     * Examples: "vi" or "vi-VN" gives vi, "en" gives en, "fr" or no header gives DEFAULT_LOCALE.
     * The bean name must be "localeResolver", because DispatcherServlet looks for this exact name.
     * After it runs, the language is kept in LocaleContextHolder for the rest of the request.
     */
    @Bean
    public LocaleResolver localeResolver() {
        AcceptHeaderLocaleResolver resolver = new AcceptHeaderLocaleResolver();
        resolver.setSupportedLocales(SUPPORTED_LOCALES);
        resolver.setDefaultLocale(DEFAULT_LOCALE);
        return resolver;
    }

    /**
     * Part 3 (step 1): a validator that reads its texts from our MessageSource.
     * Without this, "{validation.name.required}" in a DTO would be shown as plain text,
     * because Bean Validation only knows its own built-in texts.
     */
    @Bean
    LocalValidatorFactoryBean validatorFactory(MessageSource messageSource) {
        LocalValidatorFactoryBean factory = new LocalValidatorFactoryBean();
        factory.setValidationMessageSource(messageSource);
        return factory;
    }

    /**
     * Part 3 (step 2): tell Spring MVC to use the validator above for @Valid on request bodies.
     * (This is the WebMvcConfigurer method, that is why this class implements WebMvcConfigurer.)
     */
    @Override
    public Validator getValidator() {
        return validatorFactory(messageSource());
    }
}
