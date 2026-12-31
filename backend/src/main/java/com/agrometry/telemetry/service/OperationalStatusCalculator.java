package com.agrometry.telemetry.service;

import com.agrometry.telemetry.dto.TelemetryPayload;
import com.agrometry.telemetry.model.OperationalStatus;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.function.BooleanSupplier;

final class OperationalStatusCalculator {

    /** Por debajo de esta velocidad se considera quieta: el GPS informa movimientos mínimos estando detenida. */
    private static final BigDecimal MIN_MOVING_SPEED_KMH = BigDecimal.ONE;

    /** Cubre a las pulverizadoras, que son las que trabajan más rápido. */
    private static final BigDecimal MAX_WORKING_SPEED_KMH = BigDecimal.valueOf(20);

    private OperationalStatusCalculator() {
    }

    /**
     * Devuelve vacío si faltan los sensores necesarios. La ubicación en un lote se consulta solo
     * cuando define el resultado, para no ir a la base en cada mensaje.
     */
    static Optional<OperationalStatus> calculate(TelemetryPayload payload, BooleanSupplier insideField) {
        BigDecimal rpm = payload.engineRpm();
        BigDecimal speed = payload.speedKmh();

        if (rpm != null && rpm.signum() == 0) {
            return Optional.of(OperationalStatus.DETENIDA);
        }
        if (speed == null) {
            return Optional.empty();
        }
        if (speed.compareTo(MIN_MOVING_SPEED_KMH) < 0) {
            return rpm == null ? Optional.empty() : Optional.of(OperationalStatus.RALENTI);
        }

        boolean working = payload.implementActive() != null
                ? payload.implementActive()
                : speed.compareTo(MAX_WORKING_SPEED_KMH) <= 0 && insideField.getAsBoolean();
        return Optional.of(working ? OperationalStatus.TRABAJANDO : OperationalStatus.EN_TRANSPORTE);
    }
}
