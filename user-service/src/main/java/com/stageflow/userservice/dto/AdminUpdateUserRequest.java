package com.stageflow.userservice.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Body for PUT /api/users/{id} (admin only). Every field is optional. */
public class AdminUpdateUserRequest {

    @Size(min = 1, max = 100, message = "Name must be 1-100 characters")
    private String name;

    @Pattern(regexp = "(?i)USER|ADMIN", message = "Role must be USER or ADMIN")
    private String role;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}
