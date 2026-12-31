package com.agrometry.fleet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateDeviceRequest(
        @NotBlank @Size(max = 60)
        @Pattern(regexp = "[A-Za-z0-9_-]*", message = "solo admite letras, números, guiones y guiones bajos")
        String serialNumber,
        @Size(max = 60) String model,
        @Size(max = 40) String firmwareVersion,
        @Size(max = 1000) String notes) {
}
