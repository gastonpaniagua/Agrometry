package com.agrometry.telemetry.dto;

import com.agrometry.fleet.entity.MachineType;
import com.agrometry.telemetry.model.Connectivity;
import com.agrometry.telemetry.model.OperationalStatus;
import java.time.Instant;
import java.util.UUID;

/** Último dato conocido de una máquina. Los campos sin información van en null. */
public record MachineStatusResponse(
        UUID machineId,
        String machineCode,
        MachineType machineType,
        OperationalStatus operationalStatus,
        Instant operationalStatusMeasuredAt,
        Connectivity connectivity,
        Instant lastCommunicationAt,
        LocationResponse location,
        TelemetryEventResponse lastMeasurement) {
}
