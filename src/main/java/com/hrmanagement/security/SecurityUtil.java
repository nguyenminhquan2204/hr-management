package com.hrmanagement.security;

import java.util.Optional;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Helpers to read the current caller from the SecurityContext. */
public final class SecurityUtil {

    /** Name of the JWT claim that holds the user id (set in AuthServiceImpl). */
    public static final String USER_ID_CLAIM = "userId";

    private SecurityUtil() {
    }

    /**
     * Returns the id of the logged-in user, read from the JWT "userId" claim.
     * Empty when there is no user: seeder, scheduled jobs, public register, or the
     * check-in device (API key). Audit columns stay NULL in that case.
     */
    public static Optional<Long> getCurrentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication
                && jwtAuthentication.getToken().getClaim(USER_ID_CLAIM) instanceof Number userId) {
            return Optional.of(userId.longValue());
        }
        return Optional.empty();
    }
}
