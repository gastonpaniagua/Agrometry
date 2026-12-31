package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.Operator;
import java.time.Instant;
import java.util.UUID;

public record OperatorResponse(
        UUID id,
        UUID userId,
        String fullName,
        String internalCode,
        String phone,
        String email,
        String notes,
        boolean active,
        Instant createdAt) {

    public static OperatorResponse from(Operator operator) {
        return new OperatorResponse(
                operator.getId(),
                operator.getUserId(),
                operator.getFullName(),
                operator.getInternalCode(),
                operator.getPhone(),
                operator.getEmail(),
                operator.getNotes(),
                operator.isActive(),
                operator.getCreatedAt());
    }
}
