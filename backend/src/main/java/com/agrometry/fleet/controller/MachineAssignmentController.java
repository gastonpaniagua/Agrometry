package com.agrometry.fleet.controller;

import com.agrometry.common.security.CanManageFleet;
import com.agrometry.common.web.PageResponse;
import com.agrometry.fleet.dto.AssignOperatorRequest;
import com.agrometry.fleet.dto.DeviceInstallationResponse;
import com.agrometry.fleet.dto.InstallDeviceRequest;
import com.agrometry.fleet.dto.MachineResponse;
import com.agrometry.fleet.dto.OperatorAssignmentResponse;
import com.agrometry.fleet.service.MachineAssignmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/machines/{machineId}")
public class MachineAssignmentController {

    private final MachineAssignmentService assignmentService;

    public MachineAssignmentController(MachineAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @PutMapping("/operator")
    @CanManageFleet
    MachineResponse assignOperator(@PathVariable UUID machineId, @Valid @RequestBody AssignOperatorRequest request) {
        return assignmentService.assignOperator(machineId, request.operatorId());
    }

    @DeleteMapping("/operator")
    @CanManageFleet
    MachineResponse releaseOperator(@PathVariable UUID machineId) {
        return assignmentService.releaseOperator(machineId);
    }

    @GetMapping("/operator-assignments")
    PageResponse<OperatorAssignmentResponse> operatorHistory(
            @PathVariable UUID machineId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return assignmentService.operatorHistory(machineId, page, size);
    }

    @PutMapping("/device")
    @CanManageFleet
    MachineResponse installDevice(@PathVariable UUID machineId, @Valid @RequestBody InstallDeviceRequest request) {
        return assignmentService.installDevice(machineId, request.deviceId());
    }

    @DeleteMapping("/device")
    @CanManageFleet
    MachineResponse removeDevice(@PathVariable UUID machineId) {
        return assignmentService.removeDevice(machineId);
    }

    @GetMapping("/device-installations")
    PageResponse<DeviceInstallationResponse> deviceHistory(
            @PathVariable UUID machineId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return assignmentService.deviceHistory(machineId, page, size);
    }
}
