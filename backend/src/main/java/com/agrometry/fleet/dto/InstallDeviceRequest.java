package com.agrometry.fleet.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record InstallDeviceRequest(
        @NotNull UUID deviceId) {
}
