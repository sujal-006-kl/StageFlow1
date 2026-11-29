package com.stageflow.userservice.controller;

import com.stageflow.userservice.security.JwtService;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TokenControllerTest {

    private static final String SECRET = "StageFlowJwtSecretKeyForCollegeProject2026SecureAuthentication123456789";

    @Test
    void tokenInfo_ShowsClaimsAndExpiry() {
        JwtService jwt = new JwtService(SECRET, 3_600_000L);
        String token = jwt.generateToken("demo.user@stageflow.app", "USER", 15L);
        var auth = new UsernamePasswordAuthenticationToken(
                "demo.user@stageflow.app", null, List.of(new SimpleGrantedAuthority("ROLE_USER")));

        Map<String, Object> body = new TokenController(jwt).tokenInfo("Bearer " + token, auth).getBody();

        assertNotNull(body);
        assertEquals(true, body.get("valid"));
        assertEquals("demo.user@stageflow.app", body.get("email"));
        assertEquals("USER", body.get("role"));
        assertEquals(15, ((Number) body.get("userId")).intValue());
        assertEquals(List.of("ROLE_USER"), body.get("authorities"));
        long left = ((Number) body.get("expiresInSeconds")).longValue();
        assertTrue(left > 3500 && left <= 3600, "about one hour left, was " + left);
    }
}
