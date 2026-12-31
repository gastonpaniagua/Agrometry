package com.agrometry.telemetry.event;

import com.agrometry.telemetry.dto.TelemetryPayload;
import java.time.Instant;
import java.util.UUID;

/**
 * @param machineId máquina a la que corresponde la medición
 * @param latest false si ya había una medición más nueva de esa máquina
 * @param communicatingMachineId máquina que tiene el dispositivo al recibir el mensaje; null si ninguna
 */
public record TelemetryStoredEvent(
        UUID organizationId,
        UUID machineId,
        TelemetryPayload payload,
        Instant receivedAt,
        boolean latest,
        UUID communicatingMachineId) {
}
