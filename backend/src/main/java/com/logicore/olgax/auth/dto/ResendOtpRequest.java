package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ResendOtpRequest(@NotBlank @Email String email, RoleType role) {
    public ResendOtpRequest(String email) {
        this(email, RoleType.ADMIN);
    }

    public ResendOtpRequest {
        role = role == null ? RoleType.ADMIN : role;
    }
}
