package com.hrmanagement.security;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Set;

import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hrmanagement.config.i18n.Messages;
import com.hrmanagement.dto.ApiResponse;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Authenticates the attendance check-in / check-out endpoints with a shared API key
 * sent in the X-API-Key header. Other endpoints are not touched by this filter.
 * Fails closed: if no key is configured, every request to these endpoints is rejected.
 */
public class ApiKeyAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-API-Key";
    public static final String AUTHORITY = "ROLE_ATTENDANCE_DEVICE";
    public static final String[] PROTECTED_PATHS = {
            "/api/v1/attendances/check-in",
            "/api/v1/attendances/check-out"
    };

    private static final Set<String> PATHS = Set.of(PROTECTED_PATHS);

    private static final String REJECT_MESSAGE_KEY = "error.auth.apiKey.invalid";
    private static final String REJECT_MESSAGE_DEFAULT = "Invalid or missing API key";

    private final byte[] expectedKey;

    // Null means no translation: the English default is used (for example in unit tests)
    private final Messages messages;

    public ApiKeyAuthenticationFilter(String expectedKey) {
        this(expectedKey, null);
    }

    public ApiKeyAuthenticationFilter(String expectedKey, Messages messages) {
        this.expectedKey = expectedKey == null ? new byte[0] : expectedKey.getBytes(StandardCharsets.UTF_8);
        this.messages = messages;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !(HttpMethod.POST.matches(request.getMethod()) && PATHS.contains(request.getRequestURI()));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        if (!isValid(request.getHeader(HEADER))) {
            reject(request, response);
            return;
        }

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "attendance-device", null, List.of(new SimpleGrantedAuthority(AUTHORITY))));
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    // Constant-time comparison to avoid leaking the key through response timing
    private boolean isValid(String provided) {
        if (expectedKey.length == 0 || provided == null) {
            return false;
        }
        return MessageDigest.isEqual(expectedKey, provided.getBytes(StandardCharsets.UTF_8));
    }

    private void reject(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        ApiResponse<Void> body = ApiResponse.unauthorized(
                messages == null ? REJECT_MESSAGE_DEFAULT : messages.get(request, REJECT_MESSAGE_KEY));
        response.getWriter().write(new ObjectMapper().writeValueAsString(body));
    }
}
