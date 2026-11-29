package com.stageflow.userservice.controller;

import com.stageflow.userservice.dto.AdminUpdateUserRequest;
import com.stageflow.userservice.dto.UpdateProfileRequest;
import com.stageflow.userservice.dto.UserResponse;
import com.stageflow.userservice.entity.User;
import com.stageflow.userservice.service.UserService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * User CRUD.
 *  Create -> POST   /api/auth/register              (public, see AuthController)
 *  Read   -> GET    /api/users/me                   (self)
 *            GET    /api/users/{id}                 (self or admin)
 *            GET    /api/users, /api/users/admin/all (admin)
 *  Update -> PUT    /api/users/me                   (self: name, password)
 *            PUT    /api/users/{id}                 (admin: name, role)
 *  Delete -> DELETE /api/users/{id}                 (admin)
 */
@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(Authentication authentication) {
        User user = userService.findByEmail(authentication.getName());
        return ResponseEntity.ok(new UserResponse(user));
    }

    @PutMapping("/me")
    public ResponseEntity<UserResponse> updateCurrentUser(
            Authentication authentication,
            @Valid @RequestBody UpdateProfileRequest request) {

        User updated = userService.updateProfile(authentication.getName(), request);
        return ResponseEntity.ok(new UserResponse(updated));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserResponse>> getAllUsers() {
        return ResponseEntity.ok(toResponses(userService.getAllUsers()));
    }

    @GetMapping("/admin/all")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<UserResponse>> getAllUsersForAdmin() {
        return ResponseEntity.ok(toResponses(userService.getAllUsers()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUser(
            @PathVariable Long id,
            Authentication authentication) {

        User user = userService.findById(id);
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

        if (!isAdmin && !user.getEmail().equalsIgnoreCase(authentication.getName())) {
            throw new AccessDeniedException("Not allowed to view this user");
        }
        return ResponseEntity.ok(new UserResponse(user));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody AdminUpdateUserRequest request,
            Authentication authentication) {

        User updated = userService.adminUpdateUser(id, request, authentication.getName());
        return ResponseEntity.ok(new UserResponse(updated));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long id,
            Authentication authentication) {

        userService.deleteUser(id, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    private List<UserResponse> toResponses(List<User> users) {
        return users.stream().map(UserResponse::new).toList();
    }
}
