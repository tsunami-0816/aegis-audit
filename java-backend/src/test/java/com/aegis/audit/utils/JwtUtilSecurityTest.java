package com.aegis.audit.utils;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtUtilSecurityTest {

    private static final String LEGACY_DEFAULT =
            "audit-jwt-secret-key-256-bits-minimum-length-required";

    @Test
    void rejectsLegacyDefaultSecret() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", LEGACY_DEFAULT);

        assertThrows(IllegalStateException.class, jwtUtil::validateSecret);
    }

    @Test
    void rejectsShortSecret() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "short-secret");

        assertThrows(IllegalStateException.class, jwtUtil::validateSecret);
    }

    @Test
    void rejectsPlaceholderSecret() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret",
                "change-me-generate-a-random-secret-at-least-32-bytes");

        assertThrows(IllegalStateException.class, jwtUtil::validateSecret);
    }

    @Test
    void acceptsRandomEnoughSecretAndRoundTripsToken() {
        JwtUtil jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "0123456789abcdef0123456789ABCDEF-random");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 60000L);

        assertDoesNotThrow(jwtUtil::validateSecret);
        String token = jwtUtil.generateToken("alice");
        assertEquals("alice", jwtUtil.extractUsername(token));
    }
}