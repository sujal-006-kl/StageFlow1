package com.stageflow.bookingservice.security;

import java.security.Principal;

/**
 * The logged-in user, built from the verified JWT claims.
 * getName() returns the email so Authentication.getName() keeps working.
 */
public record AuthenticatedUser(Long id, String email, String role) implements Principal {

    @Override
    public String getName() {
        return email;
    }

    public boolean isAdmin() {
        return "ADMIN".equalsIgnoreCase(role) || "ROLE_ADMIN".equalsIgnoreCase(role);
    }
}
