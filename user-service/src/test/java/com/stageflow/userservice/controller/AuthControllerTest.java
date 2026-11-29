package com.stageflow.userservice.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.stageflow.userservice.dto.LoginRequest;
import com.stageflow.userservice.dto.LoginResponse;
import com.stageflow.userservice.dto.RegisterRequest;
import com.stageflow.userservice.dto.UserResponse;
import com.stageflow.userservice.entity.Role;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.exception.InvalidCredentialsException;
import com.stageflow.userservice.security.JwtService;
import com.stageflow.userservice.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private UserService userService;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private AuthController authController;

    private RegisterRequest registerRequest;
    private LoginRequest loginRequest;

    @BeforeEach
    void setUp() {
        registerRequest = new RegisterRequest();
        registerRequest.setName("Test User");
        registerRequest.setEmail("test@example.com");
        registerRequest.setPassword("password123");

        loginRequest = new LoginRequest();
        loginRequest.setEmail("test@example.com");
        loginRequest.setPassword("password123");
    }

    @Test
    void register_CreatesUserWithRoleUser_Returns201() {
        User savedUser = new User("Test User", "test@example.com", "encodedPass", Role.USER);
        savedUser.setId(10L);

        when(userService.createUser(any(User.class))).thenReturn(savedUser);

        ResponseEntity<UserResponse> response = authController.register(registerRequest);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(10L, response.getBody().getId());
        assertEquals("Test User", response.getBody().getName());
        assertEquals("test@example.com", response.getBody().getEmail());
        assertEquals(Role.USER, response.getBody().getRole());
    }

    @Test
    void register_WithAdminRoleInBody_StillCreatesRoleUser() {
        // Security: a public sign-up must never be able to grant itself ADMIN
        registerRequest.setRole("ADMIN");
        User savedUser = new User("Test User", "test@example.com", "encodedPass", Role.USER);
        savedUser.setId(20L);

        when(userService.createUser(any(User.class))).thenReturn(savedUser);

        authController.register(registerRequest);

        org.mockito.ArgumentCaptor<User> captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(userService).createUser(captor.capture());
        assertEquals(Role.USER, captor.getValue().getRole());
    }

    @Test
    void login_ValidCredentials_ReturnsLoginResponseWithTokenAndRole() {
        User user = new User("Test User", "test@example.com", "encodedPass", Role.USER);
        user.setId(5L);

        when(userService.authenticate("test@example.com", "password123")).thenReturn(user);
        when(jwtService.generateToken("test@example.com", "USER", 5L)).thenReturn("jwt.token.mock");

        ResponseEntity<LoginResponse> response = authController.login(loginRequest);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("jwt.token.mock", response.getBody().getToken());
        assertEquals("Bearer", response.getBody().getTokenType());
        assertEquals(5L, response.getBody().getUserId());
        assertEquals("USER", response.getBody().getRole());
    }

    @Test
    void login_AdminUser_ReturnsAdminRole() {
        User admin = new User("Admin User", "test@example.com", "encodedPass", Role.ADMIN);
        admin.setId(1L);

        when(userService.authenticate("test@example.com", "password123")).thenReturn(admin);
        when(jwtService.generateToken("test@example.com", "ADMIN", 1L)).thenReturn("admin.token.mock");

        ResponseEntity<LoginResponse> response = authController.login(loginRequest);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("admin.token.mock", response.getBody().getToken());
        assertEquals("ADMIN", response.getBody().getRole());
    }

    @Test
    void login_InvalidPassword_ThrowsInvalidCredentials() {
        when(userService.authenticate("test@example.com", "password123"))
                .thenThrow(new InvalidCredentialsException());

        RuntimeException ex = assertThrows(InvalidCredentialsException.class, () -> authController.login(loginRequest));
        assertEquals("Invalid email or password", ex.getMessage());
    }
}
