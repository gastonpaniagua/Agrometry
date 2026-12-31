package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.Client;
import java.time.Instant;
import java.util.UUID;

public record ClientResponse(
        UUID id,
        String name,
        String taxId,
        String contactName,
        String phone,
        String email,
        String notes,
        boolean active,
        Instant createdAt) {

    public static ClientResponse from(Client client) {
        return new ClientResponse(
                client.getId(),
                client.getName(),
                client.getTaxId(),
                client.getContactName(),
                client.getPhone(),
                client.getEmail(),
                client.getNotes(),
                client.isActive(),
                client.getCreatedAt());
    }
}
