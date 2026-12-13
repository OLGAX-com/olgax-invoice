package com.logicore.olgax.auth.dto;

import com.logicore.olgax.auth.entity.RoleType;
import jakarta.validation.constraints.NotNull;

public record RoleUpdateRequest(@NotNull RoleType role) {
}
