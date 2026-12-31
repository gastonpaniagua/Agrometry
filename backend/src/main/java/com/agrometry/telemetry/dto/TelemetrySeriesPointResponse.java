package com.agrometry.telemetry.dto;

import java.time.Instant;

/** Un sensor sin mediciones en el intervalo va en null, no en cero. */
public record TelemetrySeriesPointResponse(
        Instant start,
        Double speedKmh,
        Double engineRpm,
        Double engineTemperatureC,
        Double maxEngineTemperatureC,
        Double fuelLevelPct) {
}
