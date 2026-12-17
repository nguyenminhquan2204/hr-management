package com.hrmanagement.config.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import com.hrmanagement.feature.auth.dto.RegisterRequest;

import jakarta.validation.ConstraintViolation;

/** Bean Validation messages come from the message bundles (no Spring context, no database). */
class ValidationMessagesTest {

    private LocalValidatorFactoryBean validator;

    @BeforeEach
    void setUp() {
        I18nConfig config = new I18nConfig();
        validator = config.validatorFactory(config.messageSource());
        validator.afterPropertiesSet();
    }

    @AfterEach
    void resetLocale() {
        LocaleContextHolder.resetLocaleContext();
    }

    private Set<String> messagesFor(Locale locale) {
        LocaleContextHolder.setLocale(locale);
        RegisterRequest request = new RegisterRequest("A", "not-an-email", "123", 0, null, null);
        return validator.validate(request).stream()
                .map(ConstraintViolation::getMessage)
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("English: messages and {min} / {max} values are filled in")
    void validate_english() {
        assertThat(messagesFor(Locale.ENGLISH)).containsExactlyInAnyOrder(
                "Name must be between 2 and 100 characters",
                "Email format is invalid",
                "Password must be at least 8 characters",
                "Age must be greater than 0");
    }

    @Test
    @DisplayName("Vietnamese: messages and {min} / {max} values are filled in")
    void validate_vietnamese() {
        assertThat(messagesFor(Locale.of("vi"))).containsExactlyInAnyOrder(
                "Tên phải có từ 2 đến 100 ký tự",
                "Email không đúng định dạng",
                "Mật khẩu phải có ít nhất 8 ký tự",
                "Tuổi phải lớn hơn 0");
    }
}
