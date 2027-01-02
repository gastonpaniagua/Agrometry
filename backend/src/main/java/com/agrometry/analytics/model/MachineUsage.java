package com.agrometry.analytics.model;

import com.agrometry.fleet.entity.MachineType;
import java.util.UUID;

/**
 * @param total todo lo que hizo la máquina en el período
 * @param inOrders la parte hecha en órdenes con hectáreas estimadas
 * @param hectares null si no hay ninguna orden con hectáreas
 * @param missingWorkingWidth si alguna orden quedó sin hectáreas por falta del ancho de labor
 */
public record MachineUsage(
        UUID machineId,
        String code,
        MachineType type,
        EngineUsage total,
        EngineUsage inOrders,
        Double hectares,
        boolean missingWorkingWidth) {

    /** Solo litros y hectáreas de las mismas órdenes: lo trabajado sin una orden no tiene superficie conocida. */
    public Double litersPerHectare() {
        boolean comparable = hectares != null && hectares > 0 && inOrders.fuelCoverage() == FuelCoverage.COMPLETA;
        return comparable ? inOrders.fuelLiters() / hectares : null;
    }
}
