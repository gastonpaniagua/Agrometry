package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.MachineType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateMachineRequest(
        @NotBlank @Size(max = 40) String code,
        @NotNull MachineType type,
        @NotBlank @Size(max = 60) String brand,
        @NotBlank @Size(max = 60) String model,
        @Min(1950) @Max(2100) Integer manufactureYear,
        @Min(1) @Max(2000) Integer powerHp,
        @Size(max = 60) String serialNumber,
        @NotNull @PositiveOrZero @Digits(integer = 9, fraction = 1) BigDecimal engineHours,
        @Positive @Digits(integer = 3, fraction = 2) BigDecimal workingWidthM,
        @Size(max = 1000) String notes,
        @NotNull Boolean active) {
}
