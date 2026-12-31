package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.DeviceInstallation;
import java.time.Instant;
import java.util.UUID;

public record DeviceInstallationResponse(
        UUID deviceId,
        String serialNumber,
        Instant installedAt,
        Instant removedAt) {

    public static DeviceInstallationResponse from(DeviceInstallation installation) {
        return new DeviceInstallationResponse(
                installation.getDevice().getId(),
                installation.getDevice().getSerialNumber(),
                installation.getInstalledAt(),
                installation.getRemovedAt());
    }
}
