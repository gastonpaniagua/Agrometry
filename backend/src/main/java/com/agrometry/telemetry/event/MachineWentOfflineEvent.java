package com.agrometry.telemetry.event;

import java.time.Instant;
import java.util.UUID;

public record MachineWentOfflineEvent(UUID organizationId, UUID machineId, Instant lastCommunicationAt) {
}
