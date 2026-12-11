package com.hrmanagement.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

/** Unit tests for the API key filter (no Spring context, no database). */
class ApiKeyAuthenticationFilterTest {

    private static final String PATH = "/api/v1/attendances/check-in";

    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final MockFilterChain chain = new MockFilterChain();

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private MockHttpServletRequest request(String method, String path, String key) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRequestURI(path);
        if (key != null) {
            request.addHeader(ApiKeyAuthenticationFilter.HEADER, key);
        }
        return request;
    }

    @Test
    @DisplayName("correct key: continues the chain and authenticates with the device authority")
    void doFilter_correctKey_authenticates() throws Exception {
        new ApiKeyAuthenticationFilter("secret").doFilter(request("POST", PATH, "secret"), response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getAuthorities())
                .anyMatch(a -> a.getAuthority().equals(ApiKeyAuthenticationFilter.AUTHORITY));
    }

    @Test
    @DisplayName("wrong key: returns 401 and stops the chain")
    void doFilter_wrongKey_returns401() throws Exception {
        new ApiKeyAuthenticationFilter("secret").doFilter(request("POST", PATH, "nope"), response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    @DisplayName("missing key: returns 401")
    void doFilter_missingKey_returns401() throws Exception {
        new ApiKeyAuthenticationFilter("secret").doFilter(request("POST", PATH, null), response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("no key configured: rejects even an empty key (fails closed)")
    void doFilter_noKeyConfigured_returns401() throws Exception {
        new ApiKeyAuthenticationFilter("").doFilter(request("POST", PATH, ""), response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    @DisplayName("other endpoint: filter does nothing")
    void doFilter_otherPath_skipsFilter() throws Exception {
        new ApiKeyAuthenticationFilter("secret").doFilter(
                request("POST", "/api/v1/attendances", null), response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
