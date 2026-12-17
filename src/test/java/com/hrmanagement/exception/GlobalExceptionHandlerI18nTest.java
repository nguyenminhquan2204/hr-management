package com.hrmanagement.exception;

import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hrmanagement.config.i18n.I18nConfig;
import com.hrmanagement.config.i18n.Messages;

/** Language selection and message translation in the error handler (no database). */
class GlobalExceptionHandlerI18nTest {

    private static final String VI = "vi";

    @RestController
    static class ThrowingController {

        @GetMapping("/not-found")
        String notFound() {
            throw new ResourceNotFoundException("User", "id", 1000L);
        }

        @GetMapping("/duplicate")
        String duplicate() {
            throw new DuplicateResourceException("Leave request", "email", "a@b.com");
        }

        @GetMapping("/keyed")
        String keyed() {
            throw new InvalidRequestException(LocalizedMessage.of("error.request.methodNotSupported", "PUT"));
        }

        @GetMapping("/forbidden")
        String forbidden() {
            throw new LocalizedAccessDeniedException(LocalizedMessage.of("error.leave.decide.staffOnly"));
        }

        @GetMapping("/plain")
        String plain() {
            throw new InvalidRequestException("Plain text rule");
        }

        @GetMapping("/boom")
        String boom() {
            throw new IllegalStateException("secret detail");
        }

        @GetMapping("/typed")
        String typed(@org.springframework.web.bind.annotation.RequestParam int number) {
            return "ok";
        }
    }

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        I18nConfig config = new I18nConfig();
        Messages messages = new Messages(config.messageSource(), config.localeResolver());
        mockMvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler(messages))
                .setLocaleResolver(config.localeResolver())
                .build();
    }

    @Test
    @DisplayName("no Accept-Language: English message, id is not formatted as 1,000")
    void notFound_noHeader_returnsEnglish() throws Exception {
        mockMvc.perform(get("/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", is("User not found with id = '1000'")));
    }

    @Test
    @DisplayName("Accept-Language vi: resource and field names are translated")
    void notFound_vi_returnsVietnamese() throws Exception {
        mockMvc.perform(get("/not-found").header(HttpHeaders.ACCEPT_LANGUAGE, VI))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message", is("Không tìm thấy Người dùng với id = '1000'")));
    }

    @Test
    @DisplayName("Accept-Language vi-VN uses the vi bundle")
    void notFound_regionalVi_returnsVietnamese() throws Exception {
        mockMvc.perform(get("/not-found").header(HttpHeaders.ACCEPT_LANGUAGE, "vi-VN,vi;q=0.9"))
                .andExpect(jsonPath("$.message", is("Không tìm thấy Người dùng với id = '1000'")));
    }

    @Test
    @DisplayName("unsupported language falls back to English")
    void notFound_unsupportedLanguage_returnsEnglish() throws Exception {
        mockMvc.perform(get("/not-found").header(HttpHeaders.ACCEPT_LANGUAGE, "fr"))
                .andExpect(jsonPath("$.message", is("User not found with id = '1000'")));
    }

    @Test
    @DisplayName("duplicate: unknown field value is shown as is, known resource is translated")
    void duplicate_vi_translatesKnownNames() throws Exception {
        mockMvc.perform(get("/duplicate").header(HttpHeaders.ACCEPT_LANGUAGE, VI))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", is("Đơn nghỉ phép đã tồn tại với email = 'a@b.com'")));
    }

    @Test
    @DisplayName("exception with a message key is translated")
    void keyedException_vi_isTranslated() throws Exception {
        mockMvc.perform(get("/keyed").header(HttpHeaders.ACCEPT_LANGUAGE, VI))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Phương thức HTTP 'PUT' không được hỗ trợ cho đường dẫn này")));
    }

    @Test
    @DisplayName("access denied by a business rule is translated (403)")
    void forbidden_vi_isTranslated() throws Exception {
        mockMvc.perform(get("/forbidden").header(HttpHeaders.ACCEPT_LANGUAGE, VI))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message", is("Chỉ HR, MANAGER hoặc SUPER_ADMIN mới được xử lý đơn này")));
    }

    @Test
    @DisplayName("exception with plain text keeps its text in every language")
    void plainException_vi_keepsText() throws Exception {
        mockMvc.perform(get("/plain").header(HttpHeaders.ACCEPT_LANGUAGE, VI))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", is("Plain text rule")));
    }

    @Test
    @DisplayName("unexpected error: translated generic message, no internal detail")
    void unexpected_vi_returnsGenericVietnamese() throws Exception {
        mockMvc.perform(get("/boom").header(HttpHeaders.ACCEPT_LANGUAGE, VI))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message", is("Đã xảy ra lỗi hệ thống, vui lòng thử lại sau")));
    }

    @Test
    @DisplayName("type mismatch: message is translated and keeps the bad value")
    void typeMismatch_vi_isTranslated() throws Exception {
        mockMvc.perform(get("/typed").param("number", "abc").header(HttpHeaders.ACCEPT_LANGUAGE, VI))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message",
                        is("Tham số 'number' có giá trị không hợp lệ 'abc', kiểu dữ liệu yêu cầu: int")));
    }
}
