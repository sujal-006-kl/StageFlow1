package com.stageflow.userservice.service;

import com.stageflow.userservice.entity.Role;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UserService userService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setName("Test User");
        testUser.setEmail("test@example.com");
        testUser.setPassword("plainPassword");
    }

    @Test
    void createUser_DefaultsToRoleUser_WhenNoRoleSpecified() {
        // Arrange
        testUser.setRole(null);
        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("plainPassword")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        User created = userService.createUser(testUser);

        // Assert
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User savedUser = captor.getValue();

        assertEquals(Role.USER, savedUser.getRole());
        assertEquals("encodedPassword", savedUser.getPassword());
        assertEquals(Role.USER, created.getRole());
    }

    @Test
    void createUser_PreservesRoleAdmin_WhenExplicitlySpecified() {
        // Arrange
        testUser.setRole(Role.ADMIN);
        when(userRepository.existsByEmail("test@example.com")).thenReturn(false);
        when(passwordEncoder.encode("plainPassword")).thenReturn("encodedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        User created = userService.createUser(testUser);

        // Assert
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User savedUser = captor.getValue();

        assertEquals(Role.ADMIN, savedUser.getRole());
        assertEquals(Role.ADMIN, created.getRole());
    }

    @Test
    void createUser_ThrowsException_WhenEmailAlreadyExists() {
        when(userRepository.existsByEmail("test@example.com")).thenReturn(true);

        RuntimeException ex = assertThrows(RuntimeException.class, () -> userService.createUser(testUser));
        assertEquals("Email already registered", ex.getMessage());
        verify(userRepository, never()).save(any());
    }

    @Test
    void authenticate_UnknownEmail_ThrowsInvalidCredentials() {
        when(userRepository.findByEmail("nobody@example.com")).thenReturn(java.util.Optional.empty());

        assertThrows(com.stageflow.userservice.exception.InvalidCredentialsException.class,
                () -> userService.authenticate("nobody@example.com", "whatever"));
    }

    @Test
    void authenticate_WrongPassword_ThrowsInvalidCredentials() {
        testUser.setPassword("hashed");
        when(userRepository.findByEmail("test@example.com")).thenReturn(java.util.Optional.of(testUser));
        when(passwordEncoder.matches("wrong", "hashed")).thenReturn(false);

        assertThrows(com.stageflow.userservice.exception.InvalidCredentialsException.class,
                () -> userService.authenticate("test@example.com", "wrong"));
    }

    @Test
    void deleteUser_AdminDeletingSelf_IsRejected() {
        testUser.setId(7L);
        when(userRepository.findById(7L)).thenReturn(java.util.Optional.of(testUser));

        assertThrows(IllegalArgumentException.class,
                () -> userService.deleteUser(7L, "test@example.com"));
        verify(userRepository, never()).delete(any());
    }

    @Test
    void adminUpdateUser_ChangesRole() {
        testUser.setId(7L);
        testUser.setRole(Role.USER);
        when(userRepository.findById(7L)).thenReturn(java.util.Optional.of(testUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        com.stageflow.userservice.dto.AdminUpdateUserRequest req = new com.stageflow.userservice.dto.AdminUpdateUserRequest();
        req.setRole("admin");

        assertEquals(Role.ADMIN, userService.adminUpdateUser(7L, req, "other-admin@example.com").getRole());
    }
}
