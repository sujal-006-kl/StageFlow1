package com.stageflow.userservice.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private JwtService jwtService;
    private final String secret = "StageFlowJwtSecretKeyForCollegeProject2026SecureAuthentication123456789";
    private final long expiration = 3600000; // 1 hour

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(secret, expiration);
    }

    @Test
    void generateToken_ContainsEmailAndRole() {
        String token = jwtService.generateToken("admin@stageflow.com", "ADMIN");

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("admin@stageflow.com", jwtService.extractEmail(token));
        assertEquals("ADMIN", jwtService.extractRole(token));
    }

    @Test
    void generateToken_ForRegularUser_ContainsUserRole() {
        String token = jwtService.generateToken("user@stageflow.com", "USER");

        assertNotNull(token);
        assertTrue(jwtService.isTokenValid(token));
        assertEquals("user@stageflow.com", jwtService.extractEmail(token));
        assertEquals("USER", jwtService.extractRole(token));
    }

    @Test
    void isTokenValid_ReturnsFalseForTamperedToken() {
        String token = jwtService.generateToken("user@stageflow.com", "USER");
        String tampered = token + "xyz";

        assertFalse(jwtService.isTokenValid(tampered));
    }
}
