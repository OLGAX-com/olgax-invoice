package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record InviteUserRequest(
        @NotBlank @Size(max = 200) String fullName,
        @NotBlank @Email @Size(max = 255) String email,
        @NotNull RoleType role,
        @NotBlank @Size(min = 12, max = 72) String temporaryPassword) {
}
