package com.hrmanagement.security;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import com.hrmanagement.common.TestDataFactory;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityUtilTest {

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("getCurrentUserId - no authentication: returns empty")
    void getCurrentUserId_noAuthentication_returnsEmpty() {
        assertThat(SecurityUtil.getCurrentUserId()).isEmpty();
    }

    @Test
    @DisplayName("getCurrentUserId - anonymous caller: returns empty")
    void getCurrentUserId_anonymous_returnsEmpty() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThat(SecurityUtil.getCurrentUserId()).isEmpty();
    }

    @Test
    @DisplayName("getCurrentUserId - API key caller (no JWT): returns empty")
    void getCurrentUserId_apiKeyCaller_returnsEmpty() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("attendance-device", null, List.of()));

        assertThat(SecurityUtil.getCurrentUserId()).isEmpty();
    }

    @Test
    @DisplayName("getCurrentUserId - JWT with userId claim: returns the id")
    void getCurrentUserId_jwtWithUserId_returnsId() {
        TestDataFactory.actAsUser(7L);

        assertThat(SecurityUtil.getCurrentUserId()).contains(7L);
    }

    @Test
    @DisplayName("getCurrentUserId - userId claim decoded as Integer: still returns the id")
    void getCurrentUserId_integerClaim_returnsId() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").claim("userId", 9).build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        assertThat(SecurityUtil.getCurrentUserId()).contains(9L);
    }

    @Test
    @DisplayName("getCurrentUserId - JWT without userId claim: returns empty")
    void getCurrentUserId_jwtWithoutClaim_returnsEmpty() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "none").subject("a@b.c").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        assertThat(SecurityUtil.getCurrentUserId()).isEmpty();
    }
}
