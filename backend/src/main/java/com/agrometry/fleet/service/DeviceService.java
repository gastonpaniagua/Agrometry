package com.agrometry.fleet.service;

import com.agrometry.common.error.ConflictException;
import com.agrometry.common.error.ResourceNotFoundException;
import com.agrometry.common.security.CurrentUser;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.CreateDeviceRequest;
import com.agrometry.fleet.dto.DeviceResponse;
import com.agrometry.fleet.dto.UpdateDeviceRequest;
import com.agrometry.fleet.entity.Device;
import com.agrometry.fleet.repository.DeviceInstallationRepository;
import com.agrometry.fleet.repository.DeviceRepository;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {

    private static final Sort BY_SERIAL = Sort.by("serialNumber");

    private final DeviceRepository deviceRepository;
    private final DeviceInstallationRepository installationRepository;
    private final CurrentUser currentUser;

    public DeviceService(
            DeviceRepository deviceRepository,
            DeviceInstallationRepository installationRepository,
            CurrentUser currentUser) {
        this.deviceRepository = deviceRepository;
        this.installationRepository = installationRepository;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public PageResponse<DeviceResponse> list(boolean includeInactive, int page, int size) {
        return PageResponse.from(deviceRepository
                .search(currentUser.organizationId(), includeInactive, PageRequest.of(page, size, BY_SERIAL))
                .map(DeviceResponse::from));
    }

    @Transactional(readOnly = true)
    public DeviceResponse get(UUID id) {
        return DeviceResponse.from(findInCurrentOrganization(id));
    }

    @Transactional
    public DeviceResponse create(CreateDeviceRequest request) {
        UUID organizationId = currentUser.organizationId();
        if (deviceRepository.existsByOrganizationIdAndSerialNumber(organizationId, request.serialNumber())) {
            throw new ConflictException("Ya existe un dispositivo con ese número de serie");
        }

        Device device = new Device(organizationId);
        device.update(request.serialNumber(), request.model(), request.firmwareVersion(), request.notes());
        return DeviceResponse.from(deviceRepository.saveAndFlush(device));
    }

    @Transactional
    public DeviceResponse update(UUID id, UpdateDeviceRequest request) {
        Device device = findInCurrentOrganization(id);
        if (!request.active() && installationRepository.existsByDeviceIdAndRemovedAtIsNull(id)) {
            throw new ConflictException("El dispositivo está instalado en una máquina: retiralo antes de darlo de baja");
        }

        // El número de serie no se edita: identifica al equipo físico y forma parte del tópico MQTT.
        device.update(device.getSerialNumber(), request.model(), request.firmwareVersion(), request.notes());
        device.setActive(request.active());
        return DeviceResponse.from(device);
    }

    Device findActiveInCurrentOrganization(UUID id) {
        Device device = findInCurrentOrganization(id);
        if (!device.isActive()) {
            throw new ConflictException("El dispositivo está dado de baja");
        }
        return device;
    }

    private Device findInCurrentOrganization(UUID id) {
        return deviceRepository.findByIdAndOrganizationId(id, currentUser.organizationId())
                .orElseThrow(() -> new ResourceNotFoundException("Dispositivo no encontrado"));
    }
}
