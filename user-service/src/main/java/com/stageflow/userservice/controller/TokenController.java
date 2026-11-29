package com.stageflow.userservice.controller;

import com.stageflow.userservice.security.JwtService;

import io.jsonwebtoken.Claims;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * JWT check:  GET /api/users/me/token  (Authorization: Bearer <token>)
 *
 * Only reachable with a valid token (Spring Security returns 401 for a missing, tampered
 * or expired one). Shows what the server read from the token, which is handy in Postman.
 */
@RestController
@RequestMapping("/api/users/me")
public class TokenController {

    private final JwtService jwtService;

    public TokenController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @GetMapping("/token")
    public ResponseEntity<Map<String, Object>> tokenInfo(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization,
            Authentication authentication) {

        Claims claims = jwtService.extractAllClaims(authorization.substring("Bearer ".length()).trim());
        Instant issued = claims.getIssuedAt().toInstant();
        Instant expires = claims.getExpiration().toInstant();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("valid", true);
        body.put("email", claims.getSubject());
        body.put("role", claims.get("role", String.class));
        body.put("userId", claims.get("userId"));
        body.put("authorities", authentication.getAuthorities().stream().map(Object::toString).toList());
        body.put("issuedAt", issued.toString());
        body.put("expiresAt", expires.toString());
        body.put("expiresInSeconds", Math.max(0, expires.getEpochSecond() - Instant.now().getEpochSecond()));
        return ResponseEntity.ok(body);
    }
}
