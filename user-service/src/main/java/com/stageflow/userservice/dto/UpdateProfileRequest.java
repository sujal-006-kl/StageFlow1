package com.stageflow.userservice.dto;

import jakarta.validation.constraints.Size;

/** Body for PUT /api/users/me. Every field is optional; only non-null fields change. */
public class UpdateProfileRequest {

    @Size(min = 1, max = 100, message = "Name must be 1-100 characters")
    private String name;

    @Size(min = 6, message = "Password must be at least 6 characters")
    private String password;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
