package com.stageflow.userservice.service;

import com.stageflow.userservice.entity.Role;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.exception.ResourceNotFoundException;
import com.stageflow.userservice.repository.UserRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Locale;

/**
 * Demo mode: one demo member and one demo admin for quick logins (presentations, testing).
 *
 * Switched on with STAGEFLOW_DEMO_ENABLED=true (off by default). The login page's one-click
 * buttons use POST /api/auth/demo-login, which only works for these two accounts and only while
 * demo mode is on; no password ever reaches the browser for that.
 *
 * Password: STAGEFLOW_DEMO_PASSWORD (optional). When set, both demo accounts get that password
 * (re-applied on every startup), so they can also log in through the normal form or Postman.
 * When empty, they get a random password nobody knows.
 */
@Service
public class DemoAccountService {

    private static final Logger log = LoggerFactory.getLogger(DemoAccountService.class);

    public record DemoAccount(Role role, String name, String email) {
    }

    private final boolean enabled;
    private final String demoPassword;
    private final List<DemoAccount> accounts;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoAccountService(
            @Value("${stageflow.demo.enabled:false}") boolean enabled,
            @Value("${stageflow.demo.user-email:demo.user@stageflow.app}") String userEmail,
            @Value("${stageflow.demo.admin-email:demo.admin@stageflow.app}") String adminEmail,
            @Value("${stageflow.demo.password:}") String demoPassword,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.enabled = enabled;
        this.demoPassword = demoPassword == null ? "" : demoPassword.trim();
        this.accounts = List.of(
                new DemoAccount(Role.USER, "Demo User", userEmail.toLowerCase(Locale.ROOT)),
                new DemoAccount(Role.ADMIN, "Demo Admin", adminEmail.toLowerCase(Locale.ROOT)));
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public List<DemoAccount> getAccounts() {
        return enabled ? accounts : List.of();
    }

    /** Startup: create the demo accounts, restore their roles and apply STAGEFLOW_DEMO_PASSWORD. */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void ensureDemoAccounts() {
        ensure(true);
    }

    private void ensure(boolean syncPassword) {
        if (!enabled) {
            return;
        }
        boolean fixedPassword = !demoPassword.isEmpty();
        for (DemoAccount account : accounts) {
            User user = userRepository.findByEmail(account.email()).orElse(null);
            if (user == null) {
                String raw = fixedPassword ? demoPassword : randomPassword();
                user = new User(account.name(), account.email(), passwordEncoder.encode(raw), account.role());
                userRepository.save(user);
                log.info("Demo mode: created {} account {}", account.role(), account.email());
                continue;
            }
            boolean changed = false;
            if (user.getRole() != account.role()) {
                user.setRole(account.role());
                changed = true;
                log.info("Demo mode: restored role {} for {}", account.role(), account.email());
            }
            if (syncPassword && fixedPassword && !passwordEncoder.matches(demoPassword, user.getPassword())) {
                user.setPassword(passwordEncoder.encode(demoPassword));
                changed = true;
                log.info("Demo mode: applied STAGEFLOW_DEMO_PASSWORD to {}", account.email());
            }
            if (changed) {
                userRepository.save(user);
            }
        }
    }

    /** The demo account for a role. Throws 404 when demo mode is off. */
    @Transactional
    public User demoUserFor(String role) {
        if (!enabled) {
            throw new ResourceNotFoundException("Demo mode is turned off");
        }
        Role wanted;
        try {
            wanted = Role.valueOf(role == null ? "" : role.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Role must be USER or ADMIN");
        }
        DemoAccount account = accounts.stream()
                .filter(a -> a.role() == wanted)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Role must be USER or ADMIN"));

        ensure(false); // recreate it if it was deleted while the service was running
        return userRepository.findByEmail(account.email())
                .orElseThrow(() -> new ResourceNotFoundException("Demo account missing"));
    }

    private static String randomPassword() {
        byte[] bytes = new byte[24];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
