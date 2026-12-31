package com.agrometry.fleet.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateClientRequest(
        @NotBlank @Size(max = 120) String name,
        @Size(max = 20) String taxId,
        @Size(max = 120) String contactName,
        @Size(max = 40) String phone,
        @Email @Size(max = 254) String email,
        @Size(max = 1000) String notes) {
}
