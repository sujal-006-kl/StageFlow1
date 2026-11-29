package com.stageflow.userservice.service;

import com.stageflow.userservice.controller.DemoAuthController;
import com.stageflow.userservice.dto.LoginResponse;
import com.stageflow.userservice.entity.Role;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.exception.ResourceNotFoundException;
import com.stageflow.userservice.repository.UserRepository;
import com.stageflow.userservice.security.JwtService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DemoAccountServiceTest {

    private static final String SECRET = "StageFlowJwtSecretKeyForCollegeProject2026SecureAuthentication123456789";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private DemoAccountService enabled;
    private DemoAccountService disabled;

    @BeforeEach
    void setUp() {
        enabled = new DemoAccountService(true, "demo.user@stageflow.app", "demo.admin@stageflow.app", "", userRepository, passwordEncoder);
        disabled = new DemoAccountService(false, "demo.user@stageflow.app", "demo.admin@stageflow.app", "", userRepository, passwordEncoder);
    }

    @Test
    void disabled_ListsNoAccounts_AndRefusesLogin() {
        assertTrue(disabled.getAccounts().isEmpty());
        assertThrows(ResourceNotFoundException.class, () -> disabled.demoUserFor("ADMIN"));
        disabled.ensureDemoAccounts();
        verifyNoInteractions(userRepository);
    }

    @Test
    void enabled_CreatesBothAccountsWithRandomPasswords() {
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");

        enabled.ensureDemoAccounts();

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(userRepository, times(2)).save(saved.capture());
        assertEquals(Role.USER, saved.getAllValues().get(0).getRole());
        assertEquals(Role.ADMIN, saved.getAllValues().get(1).getRole());
        // Passwords are random, never a fixed known value
        ArgumentCaptor<String> raw = ArgumentCaptor.forClass(String.class);
        verify(passwordEncoder, times(2)).encode(raw.capture());
        assertNotEquals(raw.getAllValues().get(0), raw.getAllValues().get(1));
        assertTrue(raw.getAllValues().get(0).length() >= 24);
    }

    @Test
    void enabled_RestoresDemoAdminRoleIfChanged() {
        User demoted = new User("Demo Admin", "demo.admin@stageflow.app", "hashed", Role.USER);
        User user = new User("Demo User", "demo.user@stageflow.app", "hashed", Role.USER);
        when(userRepository.findByEmail("demo.user@stageflow.app")).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("demo.admin@stageflow.app")).thenReturn(Optional.of(demoted));

        enabled.ensureDemoAccounts();

        assertEquals(Role.ADMIN, demoted.getRole());
        verify(userRepository).save(demoted);
        verify(userRepository, never()).save(user);
    }

    @Test
    void enabled_RejectsUnknownRole() {
        assertThrows(IllegalArgumentException.class, () -> enabled.demoUserFor("SUPERUSER"));
    }

    @Test
    void demoLogin_IssuesTokenWithTheDemoAccountsRole() {
        User admin = new User("Demo Admin", "demo.admin@stageflow.app", "hashed", Role.ADMIN);
        admin.setId(42L);
        User user = new User("Demo User", "demo.user@stageflow.app", "hashed", Role.USER);
        when(userRepository.findByEmail("demo.user@stageflow.app")).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("demo.admin@stageflow.app")).thenReturn(Optional.of(admin));

        JwtService jwt = new JwtService(SECRET, 3600000L);
        DemoAuthController controller = new DemoAuthController(enabled, jwt);

        LoginResponse response = controller.demoLogin(Map.of("role", "admin")).getBody();

        assertNotNull(response);
        assertEquals("ADMIN", response.getRole());
        assertEquals(42L, response.getUserId());
        assertEquals("demo.admin@stageflow.app", jwt.extractEmail(response.getToken()));
        assertEquals("ADMIN", jwt.extractRole(response.getToken()));
        verify(userRepository, never()).save(any());
    }

    @Test
    void fixedPassword_IsUsedForNewAccounts() {
        DemoAccountService withPw = new DemoAccountService(true, "demo.user@stageflow.app", "demo.admin@stageflow.app", "Demo@2026", userRepository, passwordEncoder);
        when(userRepository.findByEmail(anyString())).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Demo@2026")).thenReturn("hashed-demo");

        withPw.ensureDemoAccounts();

        verify(passwordEncoder, times(2)).encode("Demo@2026");
        verify(userRepository, times(2)).save(any(User.class));
    }

    @Test
    void fixedPassword_IsReappliedOnStartupWhenItChanged() {
        DemoAccountService withPw = new DemoAccountService(true, "demo.user@stageflow.app", "demo.admin@stageflow.app", "Demo@2026", userRepository, passwordEncoder);
        User user = new User("Demo User", "demo.user@stageflow.app", "old-hash", Role.USER);
        User admin = new User("Demo Admin", "demo.admin@stageflow.app", "current-hash", Role.ADMIN);
        when(userRepository.findByEmail("demo.user@stageflow.app")).thenReturn(Optional.of(user));
        when(userRepository.findByEmail("demo.admin@stageflow.app")).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches("Demo@2026", "old-hash")).thenReturn(false);
        when(passwordEncoder.matches("Demo@2026", "current-hash")).thenReturn(true);
        when(passwordEncoder.encode("Demo@2026")).thenReturn("new-hash");

        withPw.ensureDemoAccounts();

        assertEquals("new-hash", user.getPassword());
        assertEquals("current-hash", admin.getPassword());
        verify(userRepository).save(user);
        verify(userRepository, never()).save(admin);
    }
}
