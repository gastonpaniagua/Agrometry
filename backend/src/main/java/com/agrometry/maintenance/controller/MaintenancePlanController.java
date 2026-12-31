package com.agrometry.maintenance.controller;

import com.agrometry.common.security.CanServiceMachines;
import com.agrometry.maintenance.dto.CreateMaintenancePlanRequest;
import com.agrometry.maintenance.dto.MaintenancePlanResponse;
import com.agrometry.maintenance.dto.UpdateMaintenancePlanRequest;
import com.agrometry.maintenance.service.MaintenancePlanService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/maintenance/plans")
public class MaintenancePlanController {

    private final MaintenancePlanService planService;

    public MaintenancePlanController(MaintenancePlanService planService) {
        this.planService = planService;
    }

    @GetMapping
    List<MaintenancePlanResponse> list(
            @RequestParam(required = false) UUID machineId,
            @RequestParam(defaultValue = "false") boolean includeInactive) {
        return planService.list(machineId, includeInactive);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @CanServiceMachines
    MaintenancePlanResponse create(@Valid @RequestBody CreateMaintenancePlanRequest request) {
        return planService.create(request);
    }

    @PutMapping("/{id}")
    @CanServiceMachines
    MaintenancePlanResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateMaintenancePlanRequest request) {
        return planService.update(id, request);
    }
}
