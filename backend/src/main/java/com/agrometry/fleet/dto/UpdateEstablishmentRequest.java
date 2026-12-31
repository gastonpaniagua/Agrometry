package com.agrometry.fleet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UpdateEstablishmentRequest(
        @NotNull UUID clientId,
        @NotBlank @Size(max = 120) String name,
        @Size(max = 120) String locality,
        @Size(max = 1000) String notes,
        @NotNull Boolean active) {
}
