package com.stageflow.userservice.controller;

import com.stageflow.userservice.dto.LoginRequest;
import com.stageflow.userservice.dto.LoginResponse;
import com.stageflow.userservice.dto.RegisterRequest;
import com.stageflow.userservice.dto.UserResponse;
import com.stageflow.userservice.entity.Role;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.security.JwtService;
import com.stageflow.userservice.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final JwtService jwtService;

    public AuthController(
            UserService userService,
            JwtService jwtService) {

        this.userService = userService;
        this.jwtService = jwtService;
    }

    // =========================
    // REGISTER
    // =========================

    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(
            @Valid @RequestBody RegisterRequest request) {

        User user = new User();

        user.setName(request.getName());
        user.setEmail(request.getEmail());
        user.setPassword(request.getPassword());
        // Public registration never grants ADMIN, whatever the request body says.
        // Admins are promoted via PUT /api/users/{id} (by another admin) or in the database.
        user.setRole(Role.USER);

        User createdUser = userService.createUser(user);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(new UserResponse(createdUser));
    }

    // =========================
    // LOGIN -> issues a signed JWT
    // =========================

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request) {

        User user = userService.authenticate(
                request.getEmail(),
                request.getPassword()
        );

        String token = jwtService.generateToken(
                user.getEmail(),
                user.getRole().name(),
                user.getId()
        );

        LoginResponse response = new LoginResponse(
                token,
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name()
        );

        return ResponseEntity.ok(response);
    }
}
