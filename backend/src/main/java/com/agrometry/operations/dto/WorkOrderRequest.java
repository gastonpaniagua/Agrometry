package com.agrometry.operations.dto;

import com.agrometry.operations.model.WorkTask;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Sirve para crear y para editar: una orden pendiente se puede cambiar entera.
 *
 * @param fieldId solo puede faltar en un transporte
 */
public record WorkOrderRequest(
        @NotNull WorkTask task,
        @Size(max = 60) String crop,
        @NotNull UUID establishmentId,
        UUID fieldId,
        @NotNull UUID machineId,
        @NotNull UUID operatorId,
        LocalDate plannedDate,
        @Size(max = 1000) String notes) {
}
