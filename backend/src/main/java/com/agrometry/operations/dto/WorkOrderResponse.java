package com.agrometry.operations.dto;

import com.agrometry.operations.model.WorkOrderStatus;
import com.agrometry.operations.model.WorkTask;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * @param startedAt inicio de la primera sesión
 * @param targetHectares superficie del lote; null en un transporte
 * @param estimatedHectares null si falta el ancho de labor o todavía no se calculó
 */
public record WorkOrderResponse(
        UUID id,
        WorkTask task,
        String crop,
        UUID establishmentId,
        String establishmentName,
        UUID fieldId,
        String fieldName,
        UUID machineId,
        String machineCode,
        UUID operatorId,
        String operatorName,
        LocalDate plannedDate,
        String notes,
        WorkOrderStatus status,
        Instant startedAt,
        Instant finishedAt,
        BigDecimal targetHectares,
        BigDecimal estimatedHectares,
        BigDecimal progressPct,
        Instant progressUpdatedAt) {
}
