package com.stageflow.bookingservice.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private final String secret = "StageFlowJwtSecretKeyForCollegeProject2026SecureAuthentication123456789";

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(secret);
    }

    @Test
    void generateToken_ContainsEmailAndUserRole() {
        String token = jwtService.generateToken("user@stageflow.com", "USER", 3600000);

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("user@stageflow.com", jwtService.extractEmail(token));
        assertEquals("USER", jwtService.extractRole(token));
    }

    @Test
    void generateToken_ContainsEmailAndAdminRole() {
        String token = jwtService.generateToken("admin@stageflow.com", "ADMIN", 3600000);

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("admin@stageflow.com", jwtService.extractEmail(token));
        assertEquals("ADMIN", jwtService.extractRole(token));
    }

    @Test
    void isTokenValid_ReturnsFalseForTamperedToken() {
        String token = jwtService.generateToken("user@stageflow.com", "USER", 3600000);
        String tampered = token + "xyz";

        assertFalse(jwtService.isTokenValid(tampered));
    }

    @Test
    void isTokenValid_ReturnsFalseForExpiredToken() {
        // Generate token already expired 1 second ago
        String expiredToken = jwtService.generateToken("user@stageflow.com", "USER", -1000);

        assertFalse(jwtService.isTokenValid(expiredToken));
    }
}
