package com.stageflow.userservice.service;

import com.stageflow.userservice.dto.AdminUpdateUserRequest;
import com.stageflow.userservice.dto.UpdateProfileRequest;
import com.stageflow.userservice.entity.Role;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.exception.ConflictException;
import com.stageflow.userservice.exception.InvalidCredentialsException;
import com.stageflow.userservice.exception.ResourceNotFoundException;
import com.stageflow.userservice.repository.UserRepository;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // CREATE: register a new user
    public User createUser(User user) {

        if (userRepository.existsByEmail(user.getEmail())) {
            throw new ConflictException("Email already registered");
        }

        user.setPassword(passwordEncoder.encode(user.getPassword()));

        if (user.getRole() == null) {
            user.setRole(Role.USER);
        }

        return userRepository.save(user);
    }

    // Verify login credentials. Unknown email and wrong password give the same
    // error, so the response does not reveal which emails are registered.
    public User authenticate(String email, String rawPassword) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(InvalidCredentialsException::new);

        if (!passwordEncoder.matches(rawPassword, user.getPassword())) {
            throw new InvalidCredentialsException();
        }
        return user;
    }

    // READ
    public User findByEmail(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public User findById(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + id));
    }

    // UPDATE: a user edits their own profile (name, password)
    @Transactional
    public User updateProfile(String email, UpdateProfileRequest request) {
        User user = findByEmail(email);

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }
        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }
        return userRepository.save(user);
    }

    // UPDATE: an admin edits any user (name, role)
    @Transactional
    public User adminUpdateUser(Long id, AdminUpdateUserRequest request, String actingAdminEmail) {
        User user = findById(id);

        if (request.getName() != null && !request.getName().isBlank()) {
            user.setName(request.getName().trim());
        }
        if (request.getRole() != null) {
            Role newRole = Role.valueOf(request.getRole().trim().toUpperCase());
            if (user.getEmail().equalsIgnoreCase(actingAdminEmail) && newRole != Role.ADMIN) {
                throw new IllegalArgumentException("You cannot remove your own admin role");
            }
            user.setRole(newRole);
        }
        return userRepository.save(user);
    }

    // DELETE: an admin removes a user
    @Transactional
    public void deleteUser(Long id, String actingAdminEmail) {
        User user = findById(id);
        if (user.getEmail().equalsIgnoreCase(actingAdminEmail)) {
            throw new IllegalArgumentException("You cannot delete your own account");
        }
        userRepository.delete(user);
    }
}
