package com.agrometry.fleet.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UpdateOperatorRequest(
        UUID userId,
        @NotBlank @Size(max = 120) String fullName,
        @Size(max = 40) String internalCode,
        @Size(max = 40) String phone,
        @Email @Size(max = 254) String email,
        @Size(max = 1000) String notes,
        @NotNull Boolean active) {
}
