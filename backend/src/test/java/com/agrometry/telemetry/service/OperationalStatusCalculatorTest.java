package com.agrometry.telemetry.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.agrometry.telemetry.dto.TelemetryPayload;
import com.agrometry.telemetry.model.OperationalStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class OperationalStatusCalculatorTest {

    @DisplayName("Cada combinación de motor, velocidad, implemento y lote da el estado correcto")
    @ParameterizedTest(name = "rpm={0}, km/h={1}, implemento={2}, en lote={3} -> {4}")
    @CsvSource({
            "0,    0,    false, true,  DETENIDA",
            "0,    0.4,  true,  true,  DETENIDA",
            "0,    ,     ,      false, DETENIDA",
            "850,  0,    false, true,  RALENTI",
            "850,  0.9,  true,  true,  RALENTI",
            "1900, 1,    true,  true,  TRABAJANDO",
            "1900, 8,    true,  false, TRABAJANDO",
            "1900, 8,    ,      true,  TRABAJANDO",
            "1900, 20,   ,      true,  TRABAJANDO",
            ",     8,    ,      true,  TRABAJANDO",
            "1900, 20.1, ,      true,  EN_TRANSPORTE",
            "1900, 8,    ,      false, EN_TRANSPORTE",
            "1900, 8,    false, true,  EN_TRANSPORTE",
            "1700, 28,   false, false, EN_TRANSPORTE",
            ",     0,    ,      true,  ",
            "1900, ,     true,  true,  ",
            ",     ,     ,      false, "
    })
    void combinationsGiveExpectedStatus(
            BigDecimal rpm, BigDecimal speed, Boolean implementActive, boolean insideField,
            OperationalStatus expected) {
        // Arrange
        TelemetryPayload payload = new TelemetryPayload(
                1L, Instant.now(), null, null, null, null, speed, null, rpm, null, null, null, null, null, null, null,
                implementActive, null);

        // Act
        Optional<OperationalStatus> status = OperationalStatusCalculator.calculate(payload, () -> insideField);

        // Assert
        assertThat(status).isEqualTo(Optional.ofNullable(expected));
    }
}
