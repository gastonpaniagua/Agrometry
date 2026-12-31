package com.agrometry.alerts.model;

import java.math.BigDecimal;

/** Regla vigente. El umbral y la duración son null en los tipos que no dependen de un sensor. */
public record AlertRule(
        AlertType type,
        BigDecimal threshold,
        Integer minDurationSeconds,
        AlertSeverity severity,
        boolean enabled,
        AlertRuleSource source) {
}
