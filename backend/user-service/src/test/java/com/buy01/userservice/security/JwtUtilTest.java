package com.buy01.userservice.security;

import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("JwtUtil Tests")
class JwtUtilTest {

    private JwtUtil jwtUtil;
    private final String secret = "dGhpcyBpcyBhIHZlcnkgc2VjdXJlIHNlY3JldCBrZXkgZm9yIGJ1eTAxIGp3dCB0b2tlbnMgMjAyNA==";
    private final long expiration = 86400000; // 24 hours

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "jwtSecret", secret);
        ReflectionTestUtils.setField(jwtUtil, "jwtExpiration", expiration);
    }

    @Test
    @DisplayName("Should successfully generate a valid JWT token")
    void testGenerateToken() {
        String token = jwtUtil.generateToken("user123", "johndoe", "SELLER");

        assertNotNull(token);
        assertFalse(token.isEmpty());
        assertTrue(jwtUtil.isTokenValid(token));
    }

    @Test
    @DisplayName("Should extract correct claims from JWT token")
    void testExtractClaims() {
        String token = jwtUtil.generateToken("user123", "johndoe", "SELLER");

        Claims claims = jwtUtil.extractClaims(token);
        assertEquals("user123", claims.getSubject());
        assertEquals("johndoe", claims.get("username", String.class));
        assertEquals("SELLER", claims.get("role", String.class));
    }

    @Test
    @DisplayName("Should extract correct userId from token")
    void testExtractUserId() {
        String token = jwtUtil.generateToken("user456", "alice", "CLIENT");
        String userId = jwtUtil.extractUserId(token);

        assertEquals("user456", userId);
    }

    @Test
    @DisplayName("Should identify invalid/corrupted token")
    void testInvalidToken() {
        assertFalse(jwtUtil.isTokenValid("invalid.token.string"));
    }
}

