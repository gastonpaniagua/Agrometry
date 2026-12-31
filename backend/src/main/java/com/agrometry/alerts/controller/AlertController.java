package com.agrometry.alerts.controller;

import com.agrometry.alerts.dto.AlertResponse;
import com.agrometry.alerts.model.AlertStatus;
import com.agrometry.alerts.service.AlertService;
import com.agrometry.common.security.CanServiceMachines;
import com.agrometry.common.web.PageResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService alertService;

    public AlertController(AlertService alertService) {
        this.alertService = alertService;
    }

    @GetMapping
    PageResponse<AlertResponse> list(
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) UUID machineId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return alertService.list(status, machineId, page, size);
    }

    @PatchMapping("/{id}/resolve")
    @CanServiceMachines
    AlertResponse resolve(@PathVariable UUID id) {
        return alertService.resolve(id);
    }
}
