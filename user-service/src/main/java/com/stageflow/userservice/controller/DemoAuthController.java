package com.stageflow.userservice.controller;

import com.stageflow.userservice.dto.LoginResponse;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.security.JwtService;
import com.stageflow.userservice.service.DemoAccountService;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Quick demo logins (only while STAGEFLOW_DEMO_ENABLED=true).
 *   GET  /api/auth/demo        -> { enabled, accounts: [{ role, name, email }] }
 *   POST /api/auth/demo-login  {"role":"USER"|"ADMIN"} -> same response as a normal login
 */
@RestController
@RequestMapping("/api/auth")
public class DemoAuthController {

    private final DemoAccountService demoAccountService;
    private final JwtService jwtService;

    public DemoAuthController(DemoAccountService demoAccountService, JwtService jwtService) {
        this.demoAccountService = demoAccountService;
        this.jwtService = jwtService;
    }

    @GetMapping("/demo")
    public ResponseEntity<Map<String, Object>> demoInfo() {
        List<Map<String, String>> accounts = demoAccountService.getAccounts().stream()
                .map(a -> Map.of("role", a.role().name(), "name", a.name(), "email", a.email()))
                .toList();
        return ResponseEntity.ok(Map.of("enabled", demoAccountService.isEnabled(), "accounts", accounts));
    }

    @PostMapping("/demo-login")
    public ResponseEntity<LoginResponse> demoLogin(@RequestBody(required = false) Map<String, String> body) {
        User user = demoAccountService.demoUserFor(body == null ? null : body.get("role"));
        String token = jwtService.generateToken(user.getEmail(), user.getRole().name(), user.getId());
        return ResponseEntity.ok(new LoginResponse(
                token, user.getId(), user.getName(), user.getEmail(), user.getRole().name()));
    }
}
