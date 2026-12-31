package com.agrometry.maintenance.dto;

import com.agrometry.maintenance.model.Currency;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/**
 * @param planId plan que se cumplió; sin plan, el servicio es correctivo
 * @param description obligatoria sin plan; con plan, por defecto es su nombre
 */
public record CreateMaintenanceRecordRequest(
        @NotNull UUID machineId,
        UUID planId,
        @Size(max = 200) String description,
        @NotNull LocalDate serviceDate,
        @NotNull @PositiveOrZero @Digits(integer = 9, fraction = 1) BigDecimal engineHours,
        @Size(max = 500) String parts,
        @PositiveOrZero @Digits(integer = 12, fraction = 2) BigDecimal cost,
        Currency currency) {
}
