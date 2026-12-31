package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.Establishment;
import java.time.Instant;
import java.util.UUID;

public record EstablishmentResponse(
        UUID id,
        UUID clientId,
        String clientName,
        String name,
        String locality,
        String notes,
        boolean active,
        Instant createdAt) {

    public static EstablishmentResponse from(Establishment establishment) {
        return new EstablishmentResponse(
                establishment.getId(),
                establishment.getClient().getId(),
                establishment.getClient().getName(),
                establishment.getName(),
                establishment.getLocality(),
                establishment.getNotes(),
                establishment.isActive(),
                establishment.getCreatedAt());
    }
}
