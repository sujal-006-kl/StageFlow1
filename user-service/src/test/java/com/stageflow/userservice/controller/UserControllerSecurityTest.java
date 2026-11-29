package com.stageflow.userservice.controller;

import com.stageflow.userservice.dto.UserResponse;
import com.stageflow.userservice.entity.Role;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import java.lang.reflect.Method;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserControllerSecurityTest {

    @Mock
    private UserService userService;

    @Mock
    private Authentication authentication;

    @InjectMocks
    private UserController userController;

    private User sampleUser;
    private User sampleAdmin;

    @BeforeEach
    void setUp() {
        sampleUser = new User("Surya", "surya@example.com", "secret", Role.USER);
        sampleUser.setId(3L);

        sampleAdmin = new User("Admin", "admin@example.com", "secret", Role.ADMIN);
        sampleAdmin.setId(1L);
    }

    @Test
    void getCurrentUser_ReturnsUserWithoutExposingPassword() {
        when(authentication.getName()).thenReturn("surya@example.com");
        when(userService.findByEmail("surya@example.com")).thenReturn(sampleUser);

        ResponseEntity<UserResponse> response = userController.getCurrentUser(authentication);

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(3L, response.getBody().getId());
        assertEquals("Surya", response.getBody().getName());
        assertEquals("surya@example.com", response.getBody().getEmail());
        assertEquals(Role.USER, response.getBody().getRole());
    }

    @Test
    void getAllUsersForAdmin_HasPreAuthorizeAdminAnnotation() throws NoSuchMethodException {
        Method method = UserController.class.getMethod("getAllUsersForAdmin");
        PreAuthorize preAuthorize = method.getAnnotation(PreAuthorize.class);

        assertNotNull(preAuthorize, "getAllUsersForAdmin must have @PreAuthorize annotation");
        assertEquals("hasRole('ADMIN')", preAuthorize.value(), "@PreAuthorize value must be hasRole('ADMIN')");
    }

    @Test
    void getAllUsersForAdmin_ReturnsAllUsers() {
        when(userService.getAllUsers()).thenReturn(List.of(sampleUser, sampleAdmin));

        ResponseEntity<List<UserResponse>> response = userController.getAllUsersForAdmin();

        assertNotNull(response);
        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(2, response.getBody().size());
        assertEquals("surya@example.com", response.getBody().get(0).getEmail());
        assertEquals(Role.USER, response.getBody().get(0).getRole());
        assertEquals("admin@example.com", response.getBody().get(1).getEmail());
        assertEquals(Role.ADMIN, response.getBody().get(1).getRole());
    }

    @Test
    void adminOnlyEndpoints_HavePreAuthorizeAdmin() throws NoSuchMethodException {
        Method[] adminMethods = {
                UserController.class.getMethod("getAllUsers"),
                UserController.class.getMethod("updateUser", Long.class,
                        com.stageflow.userservice.dto.AdminUpdateUserRequest.class, Authentication.class),
                UserController.class.getMethod("deleteUser", Long.class, Authentication.class)
        };
        for (Method m : adminMethods) {
            PreAuthorize preAuthorize = m.getAnnotation(PreAuthorize.class);
            assertNotNull(preAuthorize, m.getName() + " must be admin-only");
            assertEquals("hasRole('ADMIN')", preAuthorize.value());
        }
    }

    @Test
    void getUser_OtherUsersProfileAsNonAdmin_IsDenied() {
        when(userService.findById(1L)).thenReturn(sampleAdmin);
        when(authentication.getName()).thenReturn("surya@example.com");
        doReturn(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")))
                .when(authentication).getAuthorities();

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> userController.getUser(1L, authentication));
    }

    @Test
    void getUser_OwnProfile_IsAllowed() {
        when(userService.findById(3L)).thenReturn(sampleUser);
        when(authentication.getName()).thenReturn("surya@example.com");
        doReturn(List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")))
                .when(authentication).getAuthorities();

        assertEquals(3L, userController.getUser(3L, authentication).getBody().getId());
    }
}
