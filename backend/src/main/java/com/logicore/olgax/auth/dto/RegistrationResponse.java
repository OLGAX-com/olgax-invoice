package com.logicore.olgax.auth.dto;

public record RegistrationResponse(
        String status,
        String email,
        String message,
        String devOtp) {
}
