package com.agrometry.telemetry.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

/**
 * Mensaje publicado por un dispositivo. Los rangos descartan valores físicamente imposibles;
 * los anormales pero posibles se aceptan, porque son los que después disparan alertas.
 */
public record TelemetryPayload(
        @NotNull @PositiveOrZero Long sequenceNumber,
        @NotNull Instant measuredAt,
        @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
        @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
        @DecimalMin("-500") @DecimalMax("9000") BigDecimal altitudeM,
        @DecimalMin("0") @DecimalMax("10000") BigDecimal gpsAccuracyM,
        @DecimalMin("0") @DecimalMax("150") BigDecimal speedKmh,
        @DecimalMin("0") @DecimalMax("360") BigDecimal headingDeg,
        @DecimalMin("0") @DecimalMax("5000") BigDecimal engineRpm,
        @DecimalMin("-50") @DecimalMax("200") BigDecimal engineTemperatureC,
        @DecimalMin("0") @DecimalMax("150") BigDecimal engineLoadPct,
        @DecimalMin("0") @DecimalMax("200000") BigDecimal engineHours,
        @DecimalMin("0") @DecimalMax("20") BigDecimal oilPressureBar,
        @DecimalMin("0") @DecimalMax("60") BigDecimal batteryVoltage,
        @DecimalMin("0") @DecimalMax("300") BigDecimal fuelRateLph,
        @DecimalMin("0") @DecimalMax("100") BigDecimal fuelLevelPct,
        Boolean implementActive,
        Map<String, Object> extras) {

    @AssertTrue(message = "latitude y longitude deben venir juntas")
    public boolean isLocationComplete() {
        return (latitude == null) == (longitude == null);
    }
}
