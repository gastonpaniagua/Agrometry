package com.agrometry.maintenance.dto;

import com.agrometry.maintenance.model.Currency;
import com.agrometry.maintenance.model.MaintenanceType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record MaintenanceRecordResponse(
        UUID id,
        UUID machineId,
        String machineCode,
        UUID planId,
        MaintenanceType type,
        String description,
        LocalDate serviceDate,
        BigDecimal engineHours,
        String parts,
        BigDecimal cost,
        Currency currency,
        String createdByName) {
}
