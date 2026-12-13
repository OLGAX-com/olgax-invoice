package com.logicore.olgax.payment.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PaymentAnomalyResolutionRequest(
        @NotNull Decision decision,
        @Size(max = 500) String notes) {
    public enum Decision {
        APPROVE,
        REJECT
    }
}
