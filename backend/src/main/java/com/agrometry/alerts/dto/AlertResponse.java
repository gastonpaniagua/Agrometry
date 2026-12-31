package com.agrometry.alerts.dto;

import com.agrometry.alerts.model.AlertCondition;
import com.agrometry.alerts.model.AlertSeverity;
import com.agrometry.alerts.model.AlertStatus;
import com.agrometry.alerts.model.AlertType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * @param extremeValue el peor valor registrado: máximo o mínimo según la condición
 * @param resolvedByName null si sigue activa o se resolvió sola
 */
public record AlertResponse(
        UUID id,
        UUID machineId,
        String machineCode,
        AlertType type,
        AlertSeverity severity,
        AlertStatus status,
        AlertCondition condition,
        BigDecimal threshold,
        BigDecimal extremeValue,
        Instant startedAt,
        Instant lastDetectedAt,
        Instant resolvedAt,
        String resolvedByName) {
}
