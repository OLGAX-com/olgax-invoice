package com.logicore.olgax.auth.dto;

public record AuthResponse(
        Status status,
        String token,
        String refreshToken,
        String challengeToken,
        UserResponse user) {
    public enum Status {
        SUCCESS,
        FACE_REQUIRED
    }
}
