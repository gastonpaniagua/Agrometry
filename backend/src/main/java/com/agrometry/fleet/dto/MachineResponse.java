package com.agrometry.fleet.dto;

import com.agrometry.fleet.entity.DeviceInstallation;
import com.agrometry.fleet.entity.Machine;
import com.agrometry.fleet.entity.MachineType;
import com.agrometry.fleet.entity.OperatorAssignment;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record MachineResponse(
        UUID id,
        String code,
        MachineType type,
        String brand,
        String model,
        Integer manufactureYear,
        Integer powerHp,
        String serialNumber,
        BigDecimal engineHours,
        BigDecimal workingWidthM,
        String notes,
        OperatorAssignmentResponse currentOperator,
        DeviceInstallationResponse currentDevice,
        boolean active,
        Instant createdAt) {

    public static MachineResponse from(
            Machine machine, OperatorAssignment currentOperator, DeviceInstallation currentDevice) {
        return new MachineResponse(
                machine.getId(),
                machine.getCode(),
                machine.getType(),
                machine.getBrand(),
                machine.getModel(),
                machine.getManufactureYear(),
                machine.getPowerHp(),
                machine.getSerialNumber(),
                machine.getEngineHours(),
                machine.getWorkingWidthM(),
                machine.getNotes(),
                currentOperator == null ? null : OperatorAssignmentResponse.from(currentOperator),
                currentDevice == null ? null : DeviceInstallationResponse.from(currentDevice),
                machine.isActive(),
                machine.getCreatedAt());
    }
}
