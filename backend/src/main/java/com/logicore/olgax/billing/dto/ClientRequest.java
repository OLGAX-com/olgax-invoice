package com.logicore.olgax.billing.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Carries ClientRequest billing data. */
public record ClientRequest(
        @NotBlank @Size(max = 200) String name,
        @Email @Size(max = 255) String email,
        @Size(max = 50) String phone,
        @Size(max = 1000) String address,
        @Size(max = 100) String taxNo,
        boolean createPortalAccount,
        @Size(min = 12, max = 72) String portalPassword) {
}
