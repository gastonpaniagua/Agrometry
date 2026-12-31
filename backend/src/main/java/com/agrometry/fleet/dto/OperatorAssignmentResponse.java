package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.OperatorAssignment;
import java.time.Instant;
import java.util.UUID;

public record OperatorAssignmentResponse(
        UUID operatorId,
        String operatorName,
        Instant startedAt,
        Instant endedAt) {

    public static OperatorAssignmentResponse from(OperatorAssignment assignment) {
        return new OperatorAssignmentResponse(
                assignment.getOperator().getId(),
                assignment.getOperator().getFullName(),
                assignment.getStartedAt(),
                assignment.getEndedAt());
    }
}
