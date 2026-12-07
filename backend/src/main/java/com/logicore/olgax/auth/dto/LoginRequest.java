package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 72) String password,
        @NotBlank @Size(max = 255) String deviceFingerprint,
        @Size(max = 255) String deviceName,
        @Size(max = 255) String location) {
}
