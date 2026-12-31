package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.Device;
import java.time.Instant;
import java.util.UUID;

public record DeviceResponse(
        UUID id,
        String serialNumber,
        String model,
        String firmwareVersion,
        String notes,
        boolean active,
        Instant createdAt) {

    public static DeviceResponse from(Device device) {
        return new DeviceResponse(
                device.getId(),
                device.getSerialNumber(),
                device.getModel(),
                device.getFirmwareVersion(),
                device.getNotes(),
                device.isActive(),
                device.getCreatedAt());
    }
}
