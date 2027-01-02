package com.agrometry.analytics.dto;

import com.agrometry.analytics.model.EngineUsage;
import com.agrometry.analytics.model.FuelCoverage;
import java.math.BigDecimal;

/**
 * @param engineHours suma de trabajo, transporte y ralentí
 * @param fuelLiters null si no hubo mediciones de consumo; con cobertura parcial, solo lo medido
 */
public record EngineUsageResponse(
        BigDecimal engineHours,
        BigDecimal workingHours,
        BigDecimal transportHours,
        BigDecimal idleHours,
        BigDecimal fuelLiters,
        FuelCoverage fuelCoverage) {

    private static final double SECONDS_PER_HOUR = 3_600;

    static EngineUsageResponse from(EngineUsage usage) {
        FuelCoverage coverage = usage.fuelCoverage();
        return new EngineUsageResponse(
                hours(usage.engineSeconds()),
                hours(usage.workingSeconds()),
                hours(usage.transportSeconds()),
                hours(usage.idleSeconds()),
                coverage == FuelCoverage.SIN_DATOS ? null : UsageReportResponse.rounded(usage.fuelLiters()),
                coverage);
    }

    private static BigDecimal hours(double seconds) {
        return UsageReportResponse.rounded(seconds / SECONDS_PER_HOUR);
    }
}
