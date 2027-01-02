package com.agrometry.analytics.dto;

import com.agrometry.analytics.model.MachineUsage;
import com.agrometry.fleet.entity.MachineType;
import java.math.BigDecimal;
import java.util.UUID;

/**
 * @param estimatedHectares las de sus órdenes de trabajo; null si no hay ninguna con hectáreas
 * @param missingWorkingWidth si alguna orden quedó sin hectáreas por falta del ancho de labor
 * @param estimatedLitersPerHectare solo con lo consumido en esas órdenes, así que puede no coincidir con dividir
 *     el combustible total por las hectáreas
 */
public record MachineUsageResponse(
        UUID machineId,
        String machineCode,
        MachineType machineType,
        EngineUsageResponse usage,
        BigDecimal estimatedHectares,
        boolean missingWorkingWidth,
        BigDecimal estimatedLitersPerHectare) {

    static MachineUsageResponse from(MachineUsage machine) {
        return new MachineUsageResponse(
                machine.machineId(),
                machine.code(),
                machine.type(),
                EngineUsageResponse.from(machine.total()),
                UsageReportResponse.rounded(machine.hectares()),
                machine.missingWorkingWidth(),
                UsageReportResponse.rounded(machine.litersPerHectare()));
    }
}
