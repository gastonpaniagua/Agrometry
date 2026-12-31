package com.agrometry.maintenance.controller;

import com.agrometry.common.security.CanServiceMachines;
import com.agrometry.common.web.PageResponse;
import com.agrometry.maintenance.dto.CreateMaintenanceRecordRequest;
import com.agrometry.maintenance.dto.MaintenanceRecordResponse;
import com.agrometry.maintenance.service.MaintenanceRecordService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/maintenance/records")
public class MaintenanceRecordController {

    private final MaintenanceRecordService recordService;

    public MaintenanceRecordController(MaintenanceRecordService recordService) {
        this.recordService = recordService;
    }

    @GetMapping
    PageResponse<MaintenanceRecordResponse> list(
            @RequestParam(required = false) UUID machineId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return recordService.list(machineId, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanServiceMachines
    MaintenanceRecordResponse create(@Valid @RequestBody CreateMaintenanceRecordRequest request) {
        return recordService.create(request);
    }
}
