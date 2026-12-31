package com.agrometry.maintenance.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Un plan con su último servicio y las horas actuales de la máquina.
 *
 * @param lastServiceDate fecha del último servicio; si no hay, la inicial del plan
 * @param currentHours el mayor entre el valor cargado a mano y el último horómetro recibido
 * @param monitored false si el plan o la máquina están dados de baja
 */
public record MaintenancePlanState(
        UUID id,
        UUID organizationId,
        UUID machineId,
        String machineCode,
        String name,
        Integer intervalHours,
        Integer intervalDays,
        LocalDate lastServiceDate,
        BigDecimal lastServiceHours,
        BigDecimal currentHours,
        boolean active,
        boolean monitored) {

    public MaintenanceDue dueOn(LocalDate today) {
        return MaintenanceDue.calculate(this, today);
    }
}
