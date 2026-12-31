package com.agrometry.telemetry.service;

import com.agrometry.fleet.service.DeviceTrackingService;
import com.agrometry.fleet.service.FieldLocationService;
import com.agrometry.telemetry.dto.TelemetryPayload;
import com.agrometry.telemetry.model.OperationalStatus;
import com.agrometry.telemetry.repository.TelemetryRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TelemetryIngestionService {

    private static final Duration CLOCK_TOLERANCE = Duration.ofMinutes(5);

    private final DeviceTrackingService deviceTrackingService;
    private final FieldLocationService fieldLocationService;
    private final TelemetryRepository telemetryRepository;
    private final JsonMapper jsonMapper;

    public TelemetryIngestionService(
            DeviceTrackingService deviceTrackingService,
            FieldLocationService fieldLocationService,
            TelemetryRepository telemetryRepository,
            JsonMapper jsonMapper) {
        this.deviceTrackingService = deviceTrackingService;
        this.fieldLocationService = fieldLocationService;
        this.telemetryRepository = telemetryRepository;
        this.jsonMapper = jsonMapper;
    }

    /** Devuelve false si el mensaje era un duplicado. */
    @Transactional
    public boolean ingest(UUID organizationId, String deviceSerial, TelemetryPayload payload, Instant receivedAt) {
        if (payload.measuredAt().isAfter(receivedAt.plus(CLOCK_TOLERANCE))) {
            throw new TelemetryRejectedException("la fecha de medición está en el futuro");
        }

        UUID deviceId = deviceTrackingService.findActiveDeviceId(organizationId, deviceSerial)
                .orElseThrow(() -> new TelemetryRejectedException(
                        "el dispositivo no existe, está inactivo o no pertenece a la organización"));

        // La medición es de la máquina que tenía el dispositivo cuando se midió, no de la que lo tiene ahora.
        UUID machineId = deviceTrackingService.findMachineIdAt(deviceId, payload.measuredAt())
                .orElseThrow(() -> new TelemetryRejectedException(
                        "el dispositivo no estaba instalado en ninguna máquina al momento de la medición"));

        OperationalStatus status = OperationalStatusCalculator
                .calculate(payload, () -> isInsideField(organizationId, payload))
                .orElse(null);
        String extras = payload.extras() == null ? null : jsonMapper.writeValueAsString(payload.extras());
        Optional<Long> eventId = telemetryRepository.insertIfAbsent(
                organizationId, machineId, deviceId, receivedAt, payload, status, extras);
        if (eventId.isEmpty()) {
            return false;
        }

        telemetryRepository.updateLatestMeasurement(organizationId, machineId, eventId.get(), payload, status);

        // En cambio, la comunicación es de la máquina que tiene el dispositivo al recibir el mensaje.
        deviceTrackingService.findMachineIdAt(deviceId, receivedAt).ifPresent(currentMachineId ->
                telemetryRepository.updateLastCommunication(organizationId, currentMachineId, receivedAt));
        return true;
    }

    private boolean isInsideField(UUID organizationId, TelemetryPayload payload) {
        return payload.latitude() != null && fieldLocationService.isInsideActiveField(
                organizationId, payload.latitude().doubleValue(), payload.longitude().doubleValue());
    }
}
