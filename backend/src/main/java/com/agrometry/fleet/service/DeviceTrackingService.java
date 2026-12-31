package com.agrometry.fleet.service;

import com.agrometry.fleet.entity.Device;
import com.agrometry.fleet.repository.DeviceInstallationRepository;
import com.agrometry.fleet.repository.DeviceRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultas de flota para la telemetría, que llega por MQTT y no tiene un usuario autenticado. */
@Service
@Transactional(readOnly = true)
public class DeviceTrackingService {

    private final DeviceRepository deviceRepository;
    private final DeviceInstallationRepository installationRepository;

    public DeviceTrackingService(
            DeviceRepository deviceRepository, DeviceInstallationRepository installationRepository) {
        this.deviceRepository = deviceRepository;
        this.installationRepository = installationRepository;
    }

    public Optional<UUID> findActiveDeviceId(UUID organizationId, String serialNumber) {
        return deviceRepository.findByOrganizationIdAndSerialNumberAndActiveTrue(organizationId, serialNumber)
                .map(Device::getId);
    }

    public Optional<UUID> findMachineIdAt(UUID deviceId, Instant instant) {
        return installationRepository.findMachineIdAt(deviceId, instant);
    }

    public boolean hasInstalledDevice(UUID machineId) {
        return installationRepository.existsByMachineIdAndRemovedAtIsNull(machineId);
    }
}
