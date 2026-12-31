package com.agrometry.alerts.dto;

import com.agrometry.alerts.model.AlertSeverity;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;

/** El umbral y la duración son obligatorios en los tipos que dependen de un sensor. */
public record UpdateAlertRuleRequest(
        @PositiveOrZero @Digits(integer = 6, fraction = 2) BigDecimal threshold,
        @PositiveOrZero @Max(3600) Integer minDurationSeconds,
        @NotNull AlertSeverity severity,
        @NotNull Boolean enabled) {
}
