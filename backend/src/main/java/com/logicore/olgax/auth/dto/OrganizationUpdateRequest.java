package com.logicore.olgax.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizationUpdateRequest(
        @NotBlank @Size(max = 200) String name,
        @Size(max = 100) String taxId,
        @Size(min = 3, max = 3) String currency,
        @Size(max = 2000) String bankDetails) {
}
