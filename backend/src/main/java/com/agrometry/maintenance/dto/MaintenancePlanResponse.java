package com.agrometry.maintenance.dto;

import com.agrometry.maintenance.model.MaintenanceCriterion;
import com.agrometry.maintenance.model.MaintenanceDue;
import com.agrometry.maintenance.model.MaintenancePlanState;
import com.agrometry.maintenance.model.MaintenanceStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Ver {@link MaintenancePlanState} y {@link MaintenanceDue} para el significado de cada dato. */
public record MaintenancePlanResponse(
        UUID id,
        UUID machineId,
        String machineCode,
        String name,
        Integer intervalHours,
        Integer intervalDays,
        LocalDate lastServiceDate,
        BigDecimal lastServiceHours,
        BigDecimal currentHours,
        MaintenanceStatus status,
        MaintenanceCriterion dueBy,
        BigDecimal progressPct,
        BigDecimal elapsedHours,
        BigDecimal remainingHours,
        LocalDate dueDate,
        Long remainingDays,
        boolean active) {

    public static MaintenancePlanResponse from(MaintenancePlanState plan, LocalDate today) {
        MaintenanceDue due = plan.dueOn(today);
        return new MaintenancePlanResponse(
                plan.id(),
                plan.machineId(),
                plan.machineCode(),
                plan.name(),
                plan.intervalHours(),
                plan.intervalDays(),
                plan.lastServiceDate(),
                plan.lastServiceHours(),
                plan.currentHours(),
                due.status(),
                due.dueBy(),
                due.progressPct(),
                due.elapsedHours(),
                due.remainingHours(),
                due.dueDate(),
                due.remainingDays(),
                plan.active());
    }
}
