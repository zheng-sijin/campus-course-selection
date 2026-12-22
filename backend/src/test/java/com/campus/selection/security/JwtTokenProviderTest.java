package com.campus.selection.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JwtTokenProviderTest {

    private JwtTokenProvider provider;

    @BeforeEach
    void setUp() {
        JwtProperties properties = new JwtProperties();
        properties.setSecret("0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
        properties.setAccessTokenTtl(Duration.ofMinutes(30));
        properties.setIssuer("course-selection-test");
        provider = new JwtTokenProvider(properties);
    }

    @Test
    void shouldCreateAndParseToken() {
        String token = provider.createToken(1L, "admin", List.of("ADMIN", "STUDENT"));

        JwtPayload payload = provider.parse(token);

        assertEquals(1L, payload.userId());
        assertEquals("admin", payload.username());
        assertEquals(List.of("ADMIN", "STUDENT"), payload.roles());
        assertNotNull(payload.jti());
        assertTrue(payload.expiresAt().after(new java.util.Date()));
    }

    @Test
    void shouldRejectTamperedToken() {
        String token = provider.createToken(1L, "admin", List.of("ADMIN"));
        String tampered = token.substring(0, token.length() - 2) + "ab";

        assertThrows(JwtException.class, () -> provider.parse(tampered));
    }

    @Test
    void shouldRejectMalformedToken() {
        assertThrows(JwtException.class, () -> provider.parse("not-a-jwt"));
    }
}
