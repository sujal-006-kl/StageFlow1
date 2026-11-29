package com.stageflow.bookingservice.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** Reads the caller's identity from the JWT that JwtAuthenticationFilter verified. */
public final class CurrentUser {

    private CurrentUser() {
    }

    public static AuthenticatedUser require() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            if (user.id() == null) {
                throw new AuthenticationCredentialsNotFoundException(
                        "Token has no userId claim. Please log in again.");
            }
            return user;
        }
        throw new AuthenticationCredentialsNotFoundException("Authentication required");
    }
}
