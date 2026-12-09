package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PasswordResetRequest(
        @Email @Size(max = 255) String email,
        @NotNull RoleType role,
        @Size(max = 128) String token,
        @Size(min = 12, max = 72) String newPassword) {
}
