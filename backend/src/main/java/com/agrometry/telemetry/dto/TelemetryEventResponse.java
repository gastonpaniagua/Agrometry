package com.agrometry.telemetry.dto;

import com.agrometry.telemetry.model.OperationalStatus;
import java.time.Instant;
import java.util.Map;

public record TelemetryEventResponse(
        long sequenceNumber,
        Instant measuredAt,
        Instant receivedAt,
        OperationalStatus operationalStatus,
        Double latitude,
        Double longitude,
        Double altitudeM,
        Double gpsAccuracyM,
        Double speedKmh,
        Double headingDeg,
        Double engineRpm,
        Double engineTemperatureC,
        Double engineLoadPct,
        Double engineHours,
        Double oilPressureBar,
        Double batteryVoltage,
        Double fuelRateLph,
        Double fuelLevelPct,
        Boolean implementActive,
        Map<String, Object> extras) {
}
