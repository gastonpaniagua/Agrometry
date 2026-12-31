package com.agrometry.maintenance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Lleva al menos un intervalo. */
public record UpdateMaintenancePlanRequest(
        @NotBlank @Size(max = 120) String name,
        @Positive @Max(20_000) Integer intervalHours,
        @Positive @Max(3_650) Integer intervalDays,
        @NotNull Boolean active) {
}
