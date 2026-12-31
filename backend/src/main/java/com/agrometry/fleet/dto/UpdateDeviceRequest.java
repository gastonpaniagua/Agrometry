package com.agrometry.fleet.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateDeviceRequest(
        @Size(max = 60) String model,
        @Size(max = 40) String firmwareVersion,
        @Size(max = 1000) String notes,
        @NotNull Boolean active) {
}
