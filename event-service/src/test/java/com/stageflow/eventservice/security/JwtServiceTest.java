package com.stageflow.eventservice.security;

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
    void generateAndExtract_AdminRole() {
        String token = jwtService.generateToken("admin@stageflow.com", "ADMIN");

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("admin@stageflow.com", jwtService.extractEmail(token));
        assertEquals("ADMIN", jwtService.extractRole(token));
    }

    @Test
    void generateAndExtract_UserRole() {
        String token = jwtService.generateToken("user@stageflow.com", "USER");

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("user@stageflow.com", jwtService.extractEmail(token));
        assertEquals("USER", jwtService.extractRole(token));
    }

    @Test
    void isTokenValid_TamperedToken_ReturnsFalse() {
        String token = jwtService.generateToken("user@stageflow.com", "USER");
        assertFalse(jwtService.isTokenValid(token + "invalid"));
    }
}
