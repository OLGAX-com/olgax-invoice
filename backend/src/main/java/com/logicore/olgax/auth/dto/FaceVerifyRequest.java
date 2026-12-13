package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FaceVerifyRequest(
        @Size(max = 128) String challengeToken,
        @NotBlank @Size(max = 32768) String embeddingBase64) {
}
