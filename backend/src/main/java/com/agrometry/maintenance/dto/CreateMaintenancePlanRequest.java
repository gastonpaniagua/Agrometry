package com.agrometry.maintenance.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Lleva al menos un intervalo.
 *
 * @param lastServiceDate desde cuándo se cuenta; si falta, desde hoy
 * @param lastServiceHours desde qué horómetro se cuenta; si falta, desde el actual
 */
public record CreateMaintenancePlanRequest(
        @NotNull UUID machineId,
        @NotBlank @Size(max = 120) String name,
        @Positive @Max(20_000) Integer intervalHours,
        @Positive @Max(3_650) Integer intervalDays,
        LocalDate lastServiceDate,
        @PositiveOrZero @Digits(integer = 9, fraction = 1) BigDecimal lastServiceHours) {
}
